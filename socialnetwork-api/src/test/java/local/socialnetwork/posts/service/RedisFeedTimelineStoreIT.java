package local.socialnetwork.posts.service;

import local.socialnetwork.BaseIntegrationTest;

import local.socialnetwork.posts.dto.TimelineEntry;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Instant;

import java.time.temporal.ChronoUnit;

import java.util.List;
import java.util.UUID;

import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class RedisFeedTimelineStoreIT extends BaseIntegrationTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    @Autowired
    private FeedTimelineStore store;

    @Autowired
    private StringRedisTemplate redis;

    private TimelineEntry entry(int minutesAgo) {
        return new TimelineEntry(UUID.randomUUID(), NOW.minus(minutesAgo, ChronoUnit.MINUTES));
    }

    @Test
    void read_whenTimelineDoesNotExist_returnsEmptyOptional() {
        assertThat(store.read(UUID.randomUUID(), 0, 10)).isEmpty();
    }

    @Test
    void replace_thenRead_returnsNewestFirstWithOffsetAndLimit() {
        var userId = UUID.randomUUID();
        var newest = entry(1);
        var middle = entry(2);
        var oldest = entry(3);

        store.replace(userId, List.of(oldest, newest, middle));

        assertThat(store.read(userId, 0, 10)).contains(List.of(newest.postId(), middle.postId(), oldest.postId()));
        assertThat(store.read(userId, 1, 1)).contains(List.of(middle.postId()));
    }

    @Test
    void read_pastTheEndOfExistingTimeline_returnsEmptyListNotMiss() {
        var userId = UUID.randomUUID();
        store.replace(userId, List.of(entry(1)));

        assertThat(store.read(userId, 5, 10)).contains(List.of());
    }

    @Test
    void replace_withNoEntries_createsEmptyTimelineThatReadsAsEmptyList() {
        var userId = UUID.randomUUID();

        store.replace(userId, List.of());

        assertThat(store.read(userId, 0, 10)).contains(List.of());
    }

    @Test
    void pushIfExists_skipsUsersWithoutTimeline_andAddsToExistingOnes() {
        var warm = UUID.randomUUID();
        var cold = UUID.randomUUID();
        var existing = entry(10);
        store.replace(warm, List.of(existing));
        var newPostId = UUID.randomUUID();

        store.pushIfExists(List.of(warm, cold), newPostId, NOW);

        assertThat(store.read(warm, 0, 10)).contains(List.of(newPostId, existing.postId()));
        assertThat(store.read(cold, 0, 10)).isEmpty();
    }

    @Test
    void pushIfExists_toEmptyTimeline_replacesTheEmptyMarker() {
        var userId = UUID.randomUUID();
        store.replace(userId, List.of());
        var postId = UUID.randomUUID();

        store.pushIfExists(List.of(userId), postId, NOW);

        assertThat(store.read(userId, 0, 10)).contains(List.of(postId));
    }

    @Test
    void replace_trimsToCap_keepingNewest() {
        var userId = UUID.randomUUID();
        var entries = IntStream.range(1, 806).mapToObj(this::entry).toList();

        store.replace(userId, entries);

        var ids = store.read(userId, 0, 1000).orElseThrow();
        assertThat(ids).hasSize(800).first().isEqualTo(entries.get(0).postId());
        assertThat(ids).doesNotContain(entries.get(804).postId());
    }

    @Test
    void pushIfExists_atCap_dropsTheOldestEntry() {
        var userId = UUID.randomUUID();
        var entries = IntStream.range(1, 801).mapToObj(this::entry).toList();
        store.replace(userId, entries);
        var newPostId = UUID.randomUUID();

        store.pushIfExists(List.of(userId), newPostId, NOW.plus(1, ChronoUnit.MINUTES));

        var ids = store.read(userId, 0, 1000).orElseThrow();
        assertThat(ids).hasSize(800).first().isEqualTo(newPostId);
        assertThat(ids).doesNotContain(entries.get(799).postId());
    }

    @Test
    void remove_andRemovePosts_dropEntries() {
        var userA = UUID.randomUUID();
        var userB = UUID.randomUUID();
        var keep = entry(1);
        var drop = entry(2);
        store.replace(userA, List.of(keep, drop));
        store.replace(userB, List.of(keep, drop));

        store.remove(List.of(userA), drop.postId());
        store.removePosts(userB, List.of(drop.postId()));

        assertThat(store.read(userA, 0, 10)).contains(List.of(keep.postId()));
        assertThat(store.read(userB, 0, 10)).contains(List.of(keep.postId()));
    }

    @Test
    void invalidate_makesTimelineMissing() {
        var userId = UUID.randomUUID();
        store.replace(userId, List.of(entry(1)));

        store.invalidate(userId);

        assertThat(store.read(userId, 0, 10)).isEmpty();
    }

    @Test
    void timelines_expireAfterConfiguredTtl() {
        var userId = UUID.randomUUID();
        store.replace(userId, List.of(entry(1)));

        var ttl = redis.getExpire("timeline:" + userId);

        assertThat(ttl).isBetween(1L, 7L * 24 * 3600);
    }
}
