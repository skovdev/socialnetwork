package local.socialnetwork.posts.service;

import local.socialnetwork.core.config.FeedTimelineProperties;

import local.socialnetwork.follows.service.FollowService;

import local.socialnetwork.posts.service.impl.FeedFanoutServiceImpl;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;

import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;

import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.SliceImpl;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.time.Duration;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.any;

import static org.mockito.Mockito.when;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class FeedFanoutServiceImplTest {

    @Mock
    private FollowService followService;

    @Mock
    private FeedTimelineStore feedTimelineStore;

    private FeedFanoutServiceImpl fanout;

    @BeforeEach
    void setUp() {
        var properties = new FeedTimelineProperties(800, Duration.ofDays(7), 2, false);
        fanout = new FeedFanoutServiceImpl(followService, feedTimelineStore, properties, Runnable::run);
    }

    @Test
    void onPostCreated_pushesToAuthorThenToEveryFollowerBatch() {
        var authorId = UUID.randomUUID();
        var postId = UUID.randomUUID();
        var createdAt = Instant.now();
        var batch1 = List.of(UUID.randomUUID(), UUID.randomUUID());
        var batch2 = List.of(UUID.randomUUID());
        when(followService.getFollowerIds(eq(authorId), any(Pageable.class)))
                .thenReturn(new SliceImpl<>(batch1, PageRequest.of(0, 2), true))
                .thenReturn(new SliceImpl<>(batch2, PageRequest.of(1, 2), false));

        fanout.onPostCreated(authorId, postId, createdAt);

        verify(feedTimelineStore).pushIfExists(List.of(authorId), postId, createdAt);
        verify(feedTimelineStore).pushIfExists(batch1, postId, createdAt);
        verify(feedTimelineStore).pushIfExists(batch2, postId, createdAt);
    }

    @Test
    void onPostDeleted_removesFromAuthorAndFollowers() {
        var authorId = UUID.randomUUID();
        var postId = UUID.randomUUID();
        var followers = List.of(UUID.randomUUID());
        when(followService.getFollowerIds(eq(authorId), any(Pageable.class)))
                .thenReturn(new SliceImpl<>(followers, PageRequest.of(0, 2), false));

        fanout.onPostDeleted(authorId, postId);

        verify(feedTimelineStore).remove(List.of(authorId), postId);
        verify(feedTimelineStore).remove(followers, postId);
    }

    @Test
    void onPostCreated_whenFollowerLookupFails_doesNotPropagate() {
        var authorId = UUID.randomUUID();
        when(followService.getFollowerIds(eq(authorId), any(Pageable.class))).thenThrow(new IllegalStateException("db down"));

        var postId = UUID.randomUUID();
        var createdAt = Instant.now();

        fanout.onPostCreated(authorId, postId, createdAt);

        verify(feedTimelineStore).pushIfExists(List.of(authorId), postId, createdAt);
        verify(feedTimelineStore, never()).pushIfExists(eq(List.of(UUID.randomUUID())), any(), any());
    }
}
