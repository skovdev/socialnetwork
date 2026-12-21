package local.socialnetwork.posts.service.impl;

import local.socialnetwork.core.config.FeedTimelineProperties;

import local.socialnetwork.follows.service.FollowService;

import local.socialnetwork.posts.service.FeedFanoutService;
import local.socialnetwork.posts.service.FeedTimelineStore;

import local.socialnetwork.shared.transaction.AfterCommit;

import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Qualifier;

import org.springframework.data.domain.PageRequest;

import org.springframework.stereotype.Service;

import java.time.Instant;

import java.util.List;
import java.util.UUID;

import java.util.function.Consumer;

import java.util.concurrent.Executor;

import java.util.Collection;

/**
 * Default implementation of {@link FeedFanoutService}.
 */
@Slf4j
@Service
public class FeedFanoutServiceImpl implements FeedFanoutService {

    private final FollowService followService;
    private final FeedTimelineStore feedTimelineStore;
    private final FeedTimelineProperties properties;
    private final Executor feedFanoutExecutor;

    public FeedFanoutServiceImpl(FollowService followService, FeedTimelineStore feedTimelineStore,
                                 FeedTimelineProperties properties,
                                 @Qualifier("feedFanoutExecutor") Executor feedFanoutExecutor) {
        this.followService = followService;
        this.feedTimelineStore = feedTimelineStore;
        this.properties = properties;
        this.feedFanoutExecutor = feedFanoutExecutor;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void onPostCreated(UUID authorId, UUID postId, Instant createdAt) {
        AfterCommit.run(() -> feedFanoutExecutor.execute(() ->
                forAuthorAndFollowers(authorId, users -> feedTimelineStore.pushIfExists(users, postId, createdAt))));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void onPostDeleted(UUID authorId, UUID postId) {
        AfterCommit.run(() -> feedFanoutExecutor.execute(() ->
                forAuthorAndFollowers(authorId, users -> feedTimelineStore.remove(users, postId))));
    }

    /**
     * Applies {@code action} to the author and then to the followers in batches. Failures are logged and swallowed:
     * a missed timeline is repaired by its TTL, an invalidation, or lazily when a page is read.
     */
    private void forAuthorAndFollowers(UUID authorId, Consumer<Collection<UUID>> action) {
        try {
            List<UUID> uuids = List.of(authorId);
            action.accept(uuids);
            var pageNumber = 0;
            boolean hasNext;
            do {
                var followers = followService.getFollowerIds(authorId, PageRequest.of(pageNumber++, properties.fanoutBatchSize()));
                action.accept(followers.getContent());
                hasNext = followers.hasNext();
            } while (hasNext);
        } catch (RuntimeException e) {
            log.warn("Feed fan-out for author {} failed: {}", authorId, e.getMessage(), e);
        }
    }
}
