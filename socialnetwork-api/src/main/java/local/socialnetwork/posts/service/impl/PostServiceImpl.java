package local.socialnetwork.posts.service.impl;

import local.socialnetwork.auth.service.AuthAccountService;

import local.socialnetwork.core.config.FeedTimelineProperties;

import local.socialnetwork.follows.service.FollowService;

import local.socialnetwork.posts.dto.CachedPost;
import local.socialnetwork.posts.dto.TimelineEntry;

import local.socialnetwork.posts.dto.http.request.CreatePostRequestDto;
import local.socialnetwork.posts.dto.http.request.UpdatePostRequestDto;

import local.socialnetwork.posts.dto.http.response.PostResponse;

import local.socialnetwork.posts.entity.Post;

import local.socialnetwork.posts.repository.PostRepository;

import local.socialnetwork.posts.service.PostService;
import local.socialnetwork.posts.service.FeedFanoutService;
import local.socialnetwork.posts.service.FeedTimelineStore;

import local.socialnetwork.profiles.service.AuthorService;

import local.socialnetwork.shared.dto.response.AuthorSummary;

import local.socialnetwork.shared.pagination.Pages;

import local.socialnetwork.shared.exception.UserNotFoundException;
import local.socialnetwork.shared.exception.PostNotFoundException;
import local.socialnetwork.shared.exception.PostAccessDeniedException;

import lombok.RequiredArgsConstructor;

import lombok.extern.slf4j.Slf4j;

import org.springframework.cache.annotation.CacheEvict;

import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.SliceImpl;
import org.springframework.data.domain.PageRequest;

import org.springframework.stereotype.Service;

import org.springframework.transaction.annotation.Transactional;

import static local.socialnetwork.posts.config.PostsCacheConfig.POSTS_CACHE_NAME;

import java.time.Instant;

import java.util.List;
import java.util.UUID;
import java.util.Objects;

/**
 * Default implementation of {@link PostService}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PostServiceImpl implements PostService {

    private final PostRepository postRepository;
    private final AuthAccountService authAccountService;
    private final AuthorService authorService;
    private final FollowService followService;
    private final PostCacheReader postCacheReader;
    private final FeedTimelineStore feedTimelineStore;
    private final FeedFanoutService feedFanoutService;
    private final FeedTimelineProperties feedTimelineProperties;

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public PostResponse createPost(UUID authUserId, CreatePostRequestDto request) {
        var author = authAccountService.getAuthUser(authUserId);
        var post = new Post();
        post.setAuthor(author);
        post.setContent(request.content());
        post.setCreatedAt(Instant.now());
        var saved = postRepository.save(post);
        log.info("Post {} created by auth user id: {}", saved.getId(), authUserId);
        feedFanoutService.onPostCreated(authUserId, saved.getId(), saved.getCreatedAt());
        return PostResponse.from(saved, resolveAuthor(authUserId));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public PostResponse getPost(UUID postId) {
        var post = postCacheReader.read(postId);
        return new PostResponse(post.id(), resolveAuthor(post.authorId()), post.content(),
                post.createdAt(), post.updatedAt(), 0L, false);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public boolean existsById(UUID postId) {
        return postRepository.existsById(postId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public Post getPostEntity(UUID postId) {
        return findPostOrThrow(postId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public Slice<PostResponse> getFeed(Pageable pageable) {
        return withAuthors(postRepository.findAllByOrderByCreatedAtDesc(Pages.withoutClientSort(pageable)));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public Slice<PostResponse> getPostsByUsername(String username, Pageable pageable) {
        var author = authorService.findAuthorByUsername(username)
                .orElseThrow(() -> new UserNotFoundException("User '" + username + "' not found"));
        var page = postRepository.findByAuthorIdOrderByCreatedAtDesc(author.authUserId(), Pages.withoutClientSort(pageable));
        return page.map(post -> PostResponse.from(post, author.summary()));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public Slice<PostResponse> getFollowingFeed(UUID viewerId, Pageable pageable) {
        if (!followService.followsAnyone(viewerId)) {
            return getFeed(pageable);
        }
        var page = Pages.withoutClientSort(pageable);
        var offset = (int) page.getOffset();
        var size = page.getPageSize();
        if (offset + size + 1L > feedTimelineProperties.cap()) {
            return withAuthors(postRepository.findFollowingFeed(viewerId, page));
        }
        var postIds = feedTimelineStore.read(viewerId, offset, size + 1)
                .orElseGet(() -> rebuildTimeline(viewerId, offset, size + 1));
        return hydrate(viewerId, postIds, page);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    @CacheEvict(cacheNames = POSTS_CACHE_NAME, key = "#postId")
    public PostResponse updatePost(UUID authUserId, UUID postId, UpdatePostRequestDto request) {
        var post = findPostOrThrow(postId);
        requireOwner(post, authUserId);
        post.setContent(request.content());
        post.setUpdatedAt(Instant.now());
        var saved = postRepository.save(post);
        log.info("Post {} updated by auth user id: {}", postId, authUserId);
        return PostResponse.from(saved, resolveAuthor(authUserId));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    @CacheEvict(cacheNames = POSTS_CACHE_NAME, key = "#postId")
    public void deletePost(UUID authUserId, UUID postId) {
        var post = findPostOrThrow(postId);
        requireOwner(post, authUserId);
        postRepository.delete(post);
        log.info("Post {} deleted by auth user id: {}", postId, authUserId);
        feedFanoutService.onPostDeleted(authUserId, postId);
    }

    /**
     * Builds the viewer's timeline from the database (the first {@code cap} posts of their following feed), stores
     * it best-effort, and returns the requested range of it, so the request is served the same whether or not Redis
     * took the write.
     */
    private List<UUID> rebuildTimeline(UUID viewerId, int offset, int limit) {
        var entries = postRepository.findFollowingTimeline(viewerId, PageRequest.of(0, feedTimelineProperties.cap()));
        feedTimelineStore.replace(viewerId, entries);
        return entries.stream().skip(offset).limit(limit).map(TimelineEntry::postId).toList();
    }

    /**
     * Turns timeline ids into a page of responses. {@code postIds} holds up to one more id than the page size, to
     * tell whether another page follows. Ids of posts that no longer exist are skipped and dropped from the timeline.
     */
    private Slice<PostResponse> hydrate(UUID viewerId, List<UUID> postIds, Pageable page) {
        var hasNext = postIds.size() > page.getPageSize();
        var pageIds = postIds.subList(0, Math.min(postIds.size(), page.getPageSize()));
        var postsById = postCacheReader.readAll(pageIds);
        var missing = pageIds.stream().filter(postId -> !postsById.containsKey(postId)).toList();
        feedTimelineStore.removePosts(viewerId, missing);
        var posts = pageIds.stream().map(postsById::get).filter(Objects::nonNull).toList();
        var authorIds = posts.stream().map(CachedPost::authorId).distinct().toList();
        var authorsById = authorService.getAuthorSummaries(authorIds);
        var responses = posts.stream()
                .map(post -> new PostResponse(post.id(), AuthorSummary.require(authorsById, post.authorId()),
                        post.content(), post.createdAt(), post.updatedAt(), 0L, false))
                .toList();
        return new SliceImpl<>(responses, page, hasNext);
    }

    private Slice<PostResponse> withAuthors(Slice<Post> posts) {
        var authorIds = posts.getContent().stream().map(post -> post.getAuthor().getId()).distinct().toList();
        var authorsById = authorService.getAuthorSummaries(authorIds);
        return posts.map(post -> PostResponse.from(post, AuthorSummary.require(authorsById, post.getAuthor().getId())));
    }

    private Post findPostOrThrow(UUID postId) {
        return postRepository.findById(postId)
                .orElseThrow(() -> new PostNotFoundException("Post not found for id: " + postId));
    }

    private void requireOwner(Post post, UUID authUserId) {
        if (!post.getAuthor().getId().equals(authUserId)) {
            throw new PostAccessDeniedException("User " + authUserId + " is not the author of post " + post.getId());
        }
    }

    private AuthorSummary resolveAuthor(UUID authUserId) {
        return authorService.getAuthorSummary(authUserId);
    }

}
