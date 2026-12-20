package local.socialnetwork.core.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import org.springframework.boot.context.properties.ConfigurationProperties;

import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Immutable configuration of the per-user following-feed timelines kept in Redis, bound from the
 * {@code socialnetwork.feed.timeline} namespace.
 *
 * @param cap             maximum number of post ids kept per timeline; deeper pages are served from the database
 * @param ttl             how long an idle timeline is retained (refreshed on every read and push)
 * @param fanoutBatchSize how many followers are loaded and written to per batch when a post is fanned out
 * @param fanoutAsync     whether fan-out runs on a separate virtual thread after the post transaction commits
 */
@Validated
@ConfigurationProperties(prefix = "socialnetwork.feed.timeline")
public record FeedTimelineProperties(
        @Min(1) int cap,
        @NotNull Duration ttl,
        @Min(1) int fanoutBatchSize,
        boolean fanoutAsync) {
}
