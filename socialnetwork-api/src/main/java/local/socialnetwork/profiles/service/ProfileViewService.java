package local.socialnetwork.profiles.service;

import local.socialnetwork.profiles.dto.http.request.UpdateProfileRequestDto;

import local.socialnetwork.profiles.dto.http.response.MyProfileResponse;
import local.socialnetwork.profiles.dto.http.response.UserProfileResponse;

import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

/**
 * Assembles profile responses (presigned avatar URL, follow counts) so controllers deal only in DTOs.
 */
public interface ProfileViewService {

    /**
     * Returns the authenticated user's own profile.
     *
     * @param authUserId the authenticated user's id
     * @param username   the authenticated user's username, used in the not-found message
     * @throws local.socialnetwork.shared.exception.UserNotFoundException if no profile exists
     */
    MyProfileResponse getMyProfile(UUID authUserId, String username);

    /**
     * Updates the authenticated user's profile and returns the updated profile.
     */
    MyProfileResponse updateMyProfile(UUID authUserId, UpdateProfileRequestDto request);

    /**
     * Replaces the authenticated user's avatar and returns the updated profile.
     */
    MyProfileResponse updateMyAvatar(UUID authUserId, MultipartFile file);

    /**
     * Returns another user's public profile as seen by {@code viewerId}.
     *
     * @throws local.socialnetwork.shared.exception.UserNotFoundException if the user does not exist
     */
    UserProfileResponse getPublicProfile(String username, UUID viewerId);
}
