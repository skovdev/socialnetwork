package local.socialnetwork.profiles.service.impl;

import local.socialnetwork.follows.service.FollowService;

import local.socialnetwork.profiles.dto.http.request.UpdateProfileRequestDto;

import local.socialnetwork.profiles.dto.http.response.MyProfileResponse;
import local.socialnetwork.profiles.dto.http.response.UserProfileResponse;

import local.socialnetwork.profiles.entity.UserProfile;

import local.socialnetwork.profiles.service.ProfileViewService;
import local.socialnetwork.profiles.service.UserProfileService;
import local.socialnetwork.profiles.service.AvatarStorageService;

import local.socialnetwork.shared.exception.UserNotFoundException;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

import org.springframework.transaction.annotation.Transactional;

import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

/**
 * Default implementation of {@link ProfileViewService}.
 */
@Service
@RequiredArgsConstructor
public class ProfileViewServiceImpl implements ProfileViewService {

    private final UserProfileService userProfileService;
    private final AvatarStorageService avatarStorageService;
    private final FollowService followService;

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public MyProfileResponse getMyProfile(UUID authUserId, String username) {
        var profile = userProfileService.findByAuthUserId(authUserId)
                .orElseThrow(() -> new UserNotFoundException("Profile not found for user: " + username));
        return toMyResponse(profile, authUserId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public MyProfileResponse updateMyProfile(UUID authUserId, UpdateProfileRequestDto request) {
        return toMyResponse(userProfileService.update(authUserId, request), authUserId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public MyProfileResponse updateMyAvatar(UUID authUserId, MultipartFile file) {
        return toMyResponse(userProfileService.updateAvatar(authUserId, file), authUserId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public UserProfileResponse getPublicProfile(String username, UUID viewerId) {
        var profile = userProfileService.findByUsername(username)
                .orElseThrow(() -> new UserNotFoundException("User '" + username + "' not found"));
        var avatarUrl = avatarStorageService.presign(profile.getAvatarUrl());
        var summary = followService.getSummary(username, viewerId);
        return UserProfileResponse.from(profile, avatarUrl, summary);
    }

    private MyProfileResponse toMyResponse(UserProfile profile, UUID authUserId) {
        return MyProfileResponse.from(profile, avatarStorageService.presign(profile.getAvatarUrl()), followService.getCounts(authUserId));
    }
}
