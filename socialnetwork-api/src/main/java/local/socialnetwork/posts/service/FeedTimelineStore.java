package local.socialnetwork.posts.service;

import local.socialnetwork.posts.dto.TimelineEntry;

import java.time.Instant;

import java.util.List;
import java.util.UUID;
import java.util.Optional;
import java.util.Collection;

/**
 * Per-user following-feed timelines: newest-first lists of post ids kept in Redis so the feed does not have to
 * join posts with the follow graph on every request.
 * <p>
 * Timelines are an optimization, never the source of truth. Every operation fails open: when Redis is
 * unreachable, reads report a miss and writes are skipped (and logged), so callers fall back to the database.
 */
public interface FeedTimelineStore {

    /**
     * Returns up to {@code limit} post ids of {@code userId}'s timeline starting at {@code offset}, newest first,
     * or empty when the timeline does not exist (never built, expired, invalidated) or Redis is unavailable.
     * An existing timeline with nothing in the requested range returns an empty list, not an empty optional.
     */
    Optional<List<UUID>> read(UUID userId, int offset, int limit);

    /**
     * Stores {@code entries} (newest first) as {@code userId}'s timeline, merging with anything already there and
     * trimming to the configured cap. An empty list still creates the timeline, marking it as "built, no posts yet".
     */
    void replace(UUID userId, List<TimelineEntry> entries);

    /**
     * Adds a post to the timelines of {@code userIds} that already exist. Users without a timeline are skipped:
     * theirs is built from the database the next time they read their feed.
     */
    void pushIfExists(Collection<UUID> userIds, UUID postId, Instant createdAt);

    /**
     * Removes a post from the timelines of {@code userIds}.
     */
    void remove(Collection<UUID> userIds, UUID postId);

    /**
     * Removes posts that no longer exist from one user's timeline, found while hydrating a page.
     */
    void removePosts(UUID userId, Collection<UUID> postIds);

    /**
     * Drops {@code userId}'s timeline so the next read rebuilds it from the database, e.g. after the follow
     * list changed.
     */
    void invalidate(UUID userId);
}
