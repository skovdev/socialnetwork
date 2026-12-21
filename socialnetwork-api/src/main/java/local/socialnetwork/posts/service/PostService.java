package local.socialnetwork.posts.service;

import local.socialnetwork.posts.dto.http.request.CreatePostRequestDto;
import local.socialnetwork.posts.dto.http.request.UpdatePostRequestDto;

import local.socialnetwork.posts.dto.http.response.PostResponse;

import local.socialnetwork.posts.entity.Post;

import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

/**
 * Service interface for post operations.
 */
public interface PostService {

    /**
     * Creates a new post authored by {@code authUserId}.
     */
    PostResponse createPost(UUID authUserId, CreatePostRequestDto request);

    /**
     * Finds a single post by ID.
     *
     * @throws local.socialnetwork.shared.exception.PostNotFoundException if no post exists with the given ID
     */
    PostResponse getPost(UUID postId);

    /**
     * Returns whether a post with the given ID exists.
     */
    boolean existsById(UUID postId);

    /**
     * Returns the post entity with the given ID, for other features that link records to a post
     * (e.g. comments).
     *
     * @throws local.socialnetwork.shared.exception.PostNotFoundException if no post exists with the given ID
     */
    Post getPostEntity(UUID postId);

    /**
     * Returns a page of posts ordered from newest to oldest.
     */
    Slice<PostResponse> getFeed(Pageable pageable);

    /**
     * Returns a page of posts authored by the user with the given username, ordered from newest to oldest.
     *
     * @throws local.socialnetwork.shared.exception.UserNotFoundException if no user exists with the given username
     */
    Slice<PostResponse> getPostsByUsername(String username, Pageable pageable);

    /**
     * Returns a page of posts authored by {@code viewerId} or by users {@code viewerId} follows,
     * ordered from newest to oldest. Falls back to {@link #getFeed(Pageable)} when {@code viewerId}
     * follows nobody, so a new account is never shown an empty feed.
     * <p>
     * Served from the viewer's Redis timeline (filled when followed authors post) and hydrated from the post cache;
     * a missing timeline is rebuilt from the database, which is also the fallback for pages deeper than the
     * timeline cap and whenever Redis is unavailable.
     */
    Slice<PostResponse> getFollowingFeed(UUID viewerId, Pageable pageable);

    /**
     * Updates the content of the post belonging to {@code postId}, provided {@code authUserId} is the author.
     *
     * @throws local.socialnetwork.shared.exception.PostNotFoundException     if no post exists with the given ID
     * @throws local.socialnetwork.shared.exception.PostAccessDeniedException if {@code authUserId} is not the author
     */
    PostResponse updatePost(UUID authUserId, UUID postId, UpdatePostRequestDto request);

    /**
     * Deletes the post belonging to {@code postId}, provided {@code authUserId} is the author.
     *
     * @throws local.socialnetwork.shared.exception.PostNotFoundException     if no post exists with the given ID
     * @throws local.socialnetwork.shared.exception.PostAccessDeniedException if {@code authUserId} is not the author
     */
    void deletePost(UUID authUserId, UUID postId);
}
