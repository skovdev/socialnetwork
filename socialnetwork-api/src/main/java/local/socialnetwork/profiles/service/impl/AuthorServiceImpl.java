package local.socialnetwork.profiles.service.impl;

import local.socialnetwork.profiles.dto.AuthorProfile;

import local.socialnetwork.profiles.entity.UserProfile;

import local.socialnetwork.profiles.repository.UserProfileRepository;

import local.socialnetwork.profiles.service.AuthorService;
import local.socialnetwork.profiles.service.AvatarStorageService;

import local.socialnetwork.shared.dto.response.AuthorSummary;

import local.socialnetwork.shared.exception.UserNotFoundException;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;
import java.util.Optional;
import java.util.Collection;

import java.util.stream.Collectors;

/**
 * Default implementation of {@link AuthorService}.
 */
@Service
@RequiredArgsConstructor
public class AuthorServiceImpl implements AuthorService {

    private final UserProfileRepository userProfileRepository;
    private final AvatarStorageService avatarStorageService;

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public AuthorSummary getAuthorSummary(UUID authUserId) {
        var profile = userProfileRepository.findByAuthUserId(authUserId)
                .orElseThrow(() -> new UserNotFoundException("Profile not found for user id: " + authUserId));
        return toAuthorSummary(profile);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public Map<UUID, AuthorSummary> getAuthorSummaries(Collection<UUID> authUserIds) {
        return userProfileRepository.findByAuthUserIdIn(authUserIds).stream()
                .collect(Collectors.toMap(profile -> profile.getAuthUser().getId(), this::toAuthorSummary));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public Optional<AuthorProfile> findAuthorByUsername(String username) {
        return userProfileRepository.findSummaryByUsername(username)
                .map(profile -> new AuthorProfile(profile.getAuthUser().getId(), toAuthorSummary(profile)));
    }

    private AuthorSummary toAuthorSummary(UserProfile profile) {
        return new AuthorSummary(
                profile.getUsername(), profile.getDisplayName(), avatarStorageService.presign(profile.getAvatarUrl()));
    }
}
