package local.socialnetwork.posts.service.impl;

import local.socialnetwork.core.config.FeedTimelineProperties;

import local.socialnetwork.posts.dto.TimelineEntry;

import local.socialnetwork.posts.service.FeedTimelineStore;

import lombok.RequiredArgsConstructor;

import lombok.extern.slf4j.Slf4j;

import org.springframework.data.redis.connection.ReturnType;

import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;

import org.springframework.data.redis.core.ZSetOperations.TypedTuple;

import org.springframework.data.redis.core.DefaultTypedTuple;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

import java.time.Instant;

import java.time.temporal.ChronoUnit;

import java.util.List;
import java.util.UUID;
import java.util.Optional;
import java.util.Collection;
import java.util.LinkedHashSet;

/**
 * {@link FeedTimelineStore} backed by one Redis sorted set per user ({@code timeline:{userId}}): members are post
 * ids, scores are the post creation time in epoch microseconds (exactly representable as a double), so newest-first
 * order is {@code ZREVRANGE}. Posts created in the same microsecond order by id, like the SQL feed.
 * <p>
 * An existing timeline can never be an empty sorted set, so an empty one holds a single {@link #EMPTY_MARKER}
 * member with a score below any real post; it is removed as soon as a real post is added.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RedisFeedTimelineStore implements FeedTimelineStore {

    private static final String KEY_PREFIX = "timeline:";
    private static final String EMPTY_MARKER = "empty";
    private static final double EMPTY_MARKER_SCORE = -1;

    /**
     * Adds a post only to a timeline that already exists, then trims it to the cap and refreshes its TTL.
     * KEYS[1] timeline; ARGV: score, post id, cap, empty marker, ttl millis.
     */
    private static final String PUSH_IF_EXISTS_SCRIPT = """
            if redis.call('EXISTS', KEYS[1]) == 0 then return 0 end
            redis.call('ZREM', KEYS[1], ARGV[4])
            redis.call('ZADD', KEYS[1], ARGV[1], ARGV[2])
            redis.call('ZREMRANGEBYRANK', KEYS[1], 0, -(tonumber(ARGV[3]) + 1))
            redis.call('PEXPIRE', KEYS[1], ARGV[5])
            return 1""";

    private final StringRedisTemplate redis;
    private final FeedTimelineProperties properties;

    @Override
    public Optional<List<UUID>> read(UUID userId, int offset, int limit) {
        var key = key(userId);
        try {
            var members = redis.opsForZSet().reverseRange(key, offset, (long) offset + limit - 1);
            if (members == null || members.isEmpty()) {
                // Nothing in range: a missing timeline at offset 0, otherwise possibly just the end of a real one.
                return offset == 0 || !Boolean.TRUE.equals(redis.hasKey(key)) ? Optional.empty() : Optional.of(List.of());
            }
            redis.expire(key, properties.ttl());
            return Optional.of(members.stream().filter(member -> !EMPTY_MARKER.equals(member)).map(UUID::fromString).toList());
        } catch (RuntimeException e) {
            log.warn("Feed timeline unavailable, reading from the database for user {}: {}", userId, e.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public void replace(UUID userId, List<TimelineEntry> entries) {
        var key = key(userId);
        try {
            if (entries.isEmpty()) {
                redis.opsForZSet().add(key, EMPTY_MARKER, EMPTY_MARKER_SCORE);
            } else {
                var tuples = new LinkedHashSet<TypedTuple<String>>();
                entries.forEach(entry -> tuples.add(new DefaultTypedTuple<>(entry.postId().toString(), (double) micros(entry.createdAt()))));
                redis.opsForZSet().add(key, tuples);
                redis.opsForZSet().remove(key, EMPTY_MARKER);
                redis.opsForZSet().removeRange(key, 0, -(properties.cap() + 1L));
            }
            redis.expire(key, properties.ttl());
        } catch (RuntimeException e) {
            log.warn("Could not store feed timeline for user {}: {}", userId, e.getMessage());
        }
    }

    @Override
    public void pushIfExists(Collection<UUID> userIds, UUID postId, Instant createdAt) {
        if (userIds.isEmpty()) {
            return;
        }
        var script = bytes(PUSH_IF_EXISTS_SCRIPT);
        var args = new byte[][]{
                bytes(String.valueOf(micros(createdAt))), bytes(postId.toString()), bytes(String.valueOf(properties.cap())),
                bytes(EMPTY_MARKER), bytes(String.valueOf(properties.ttl().toMillis()))};
        try {
            redis.executePipelined((RedisCallback<Object>) connection -> {
                for (var userId : userIds) {
                    var keysAndArgs = new byte[1 + args.length][];
                    keysAndArgs[0] = bytes(key(userId));
                    System.arraycopy(args, 0, keysAndArgs, 1, args.length);
                    connection.scriptingCommands().eval(script, ReturnType.INTEGER, 1, keysAndArgs);
                }
                return null;
            });
        } catch (RuntimeException e) {
            log.warn("Could not push post {} to {} feed timelines: {}", postId, userIds.size(), e.getMessage());
        }
    }

    @Override
    public void remove(Collection<UUID> userIds, UUID postId) {
        if (userIds.isEmpty()) {
            return;
        }
        var member = bytes(postId.toString());
        try {
            redis.executePipelined((RedisCallback<Object>) connection -> {
                for (var userId : userIds) {
                    connection.zSetCommands().zRem(bytes(key(userId)), member);
                }
                return null;
            });
        } catch (RuntimeException e) {
            log.warn("Could not remove post {} from {} feed timelines: {}", postId, userIds.size(), e.getMessage());
        }
    }

    @Override
    public void removePosts(UUID userId, Collection<UUID> postIds) {
        if (postIds.isEmpty()) {
            return;
        }
        try {
            redis.opsForZSet().remove(key(userId), postIds.stream().map(UUID::toString).toArray());
        } catch (RuntimeException e) {
            log.warn("Could not clean feed timeline of user {}: {}", userId, e.getMessage());
        }
    }

    @Override
    public void invalidate(UUID userId) {
        try {
            redis.delete(key(userId));
        } catch (RuntimeException e) {
            log.warn("Could not invalidate feed timeline of user {}: {}", userId, e.getMessage());
        }
    }

    private static String key(UUID userId) {
        return KEY_PREFIX + userId;
    }

    private static long micros(Instant createdAt) {
        return ChronoUnit.MICROS.between(Instant.EPOCH, createdAt);
    }

    private static byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }
}
