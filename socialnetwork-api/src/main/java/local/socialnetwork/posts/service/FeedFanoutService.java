package local.socialnetwork.posts.service;

import java.time.Instant;

import java.util.UUID;

/**
 * Fans post changes out to the following-feed timelines of the author and the author's followers
 * (fan-out on write).
 */
public interface FeedFanoutService {

    /**
     * Schedules adding a new post to the timelines of its author and followers. Runs after the current transaction
     * commits (and, unless disabled, on a separate virtual thread), so the post is visible to everyone who reads
     * it and the request is not slowed by the number of followers.
     */
    void onPostCreated(UUID authorId, UUID postId, Instant createdAt);

    /**
     * Schedules removing a deleted post from the timelines of its author and followers, after the current
     * transaction commits. Entries missed here are dropped lazily when a feed page is read.
     */
    void onPostDeleted(UUID authorId, UUID postId);
}
