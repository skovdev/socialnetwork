package local.socialnetwork.posts.dto;

import java.time.Instant;

import java.util.UUID;

/**
 * A post id with its creation time: one row of a feed timeline, scored by {@code createdAt}.
 */
public record TimelineEntry(UUID postId, Instant createdAt) {}
