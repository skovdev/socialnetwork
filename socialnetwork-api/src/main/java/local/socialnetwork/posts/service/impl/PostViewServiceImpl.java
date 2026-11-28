package local.socialnetwork.posts.service.impl;

import local.socialnetwork.likes.service.LikeService;

import local.socialnetwork.posts.dto.http.request.UpdatePostRequestDto;

import local.socialnetwork.posts.dto.http.response.PostResponse;

import local.socialnetwork.posts.service.PostService;
import local.socialnetwork.posts.service.PostViewService;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Pageable;

import org.springframework.stereotype.Service;

import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Default implementation of {@link PostViewService}.
 * <p>
 * Kept separate from {@link PostServiceImpl} because the likes feature calls {@link PostService};
 * if {@code PostServiceImpl} also called {@link LikeService}, the two beans would depend on each other.
 */
@Service
@RequiredArgsConstructor
public class PostViewServiceImpl implements PostViewService {

    private final PostService postService;
    private final LikeService likeService;

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public Slice<PostResponse> getFeed(UUID viewerId, Pageable pageable) {
        return likeService.decorate(postService.getFeed(pageable), viewerId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public Slice<PostResponse> getFollowingFeed(UUID viewerId, Pageable pageable) {
        return likeService.decorate(postService.getFollowingFeed(viewerId, pageable), viewerId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public Slice<PostResponse> getPostsByUsername(String username, UUID viewerId, Pageable pageable) {
        return likeService.decorate(postService.getPostsByUsername(username, pageable), viewerId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public PostResponse getPost(UUID postId, UUID viewerId) {
        return likeService.decorate(postService.getPost(postId), viewerId);
    }

    /**
     * {@inheritDoc}
     * <p>
     * Deliberately not wrapped in a transaction of its own: {@link PostService#updatePost} evicts the
     * post cache when it returns, and that must happen after its own transaction commits, not before
     * an enclosing one does.
     */
    @Override
    public PostResponse updatePost(UUID authUserId, UUID postId, UpdatePostRequestDto request) {
        return likeService.decorate(postService.updatePost(authUserId, postId, request), authUserId);
    }
}
