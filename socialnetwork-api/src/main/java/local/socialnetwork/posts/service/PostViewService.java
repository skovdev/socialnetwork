package local.socialnetwork.posts.service;

import local.socialnetwork.posts.dto.http.request.UpdatePostRequestDto;

import local.socialnetwork.posts.dto.http.response.PostResponse;

import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

/**
 * Returns posts as a given viewer sees them: content and author from {@link PostService}, plus the
 * viewer-specific like fields from the likes feature. Controllers that return posts use this service,
 * so the two are always combined the same way.
 */
public interface PostViewService {

    /**
     * Returns a page of posts ordered from newest to oldest.
     */
    Slice<PostResponse> getFeed(UUID viewerId, Pageable pageable);

    /**
     * Returns a page of posts authored by {@code viewerId} or by users they follow, newest first.
     * Falls back to {@link #getFeed(UUID, Pageable)} when {@code viewerId} follows nobody.
     */
    Slice<PostResponse> getFollowingFeed(UUID viewerId, Pageable pageable);

    /**
     * Returns a page of posts authored by the user with the given username, newest first.
     *
     * @throws local.socialnetwork.shared.exception.UserNotFoundException if no user exists with the given username
     */
    Slice<PostResponse> getPostsByUsername(String username, UUID viewerId, Pageable pageable);

    /**
     * Returns a single post by ID.
     *
     * @throws local.socialnetwork.shared.exception.PostNotFoundException if no post exists with the given ID
     */
    PostResponse getPost(UUID postId, UUID viewerId);

    /**
     * Updates a post (see {@link PostService#updatePost}) and returns it as its author sees it.
     */
    PostResponse updatePost(UUID authUserId, UUID postId, UpdatePostRequestDto request);
}
