package local.socialnetwork.profiles.service;

import local.socialnetwork.profiles.dto.AuthorProfile;

import local.socialnetwork.shared.dto.response.AuthorSummary;

import java.util.Map;
import java.util.UUID;
import java.util.Optional;
import java.util.Collection;

/**
 * Read-only author lookups used by other features (posts, comments, likes, follows) to show who
 * wrote or did something. Returns only the public shape of a profile, never the entity.
 */
public interface AuthorService {

    /**
     * Returns the public author summary (with a freshly presigned avatar URL) for {@code authUserId}.
     *
     * @throws local.socialnetwork.shared.exception.UserNotFoundException if no profile exists for the given user
     */
    AuthorSummary getAuthorSummary(UUID authUserId);

    /**
     * Batch variant of {@link #getAuthorSummary(UUID)} for rendering feeds/lists efficiently.
     * Auth-user IDs without a matching profile are simply omitted from the result.
     */
    Map<UUID, AuthorSummary> getAuthorSummaries(Collection<UUID> authUserIds);

    /**
     * Resolves the owning auth-user ID and public author summary for a profile by username.
     */
    Optional<AuthorProfile> findAuthorByUsername(String username);
}
