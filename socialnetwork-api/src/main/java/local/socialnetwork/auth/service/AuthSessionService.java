package local.socialnetwork.auth.service;

import local.socialnetwork.auth.dto.AuthTokens;

import local.socialnetwork.auth.dto.http.request.LoginRequest;

import java.util.UUID;

/**
 * Sign-in sessions: login, refresh-token rotation and logout.
 */
public interface AuthSessionService {
    AuthTokens login(LoginRequest request, String clientIp);

    /**
     * Rotates {@code rawRefreshToken}: it is consumed and a new access + refresh token pair is issued.
     *
     * @throws local.socialnetwork.shared.exception.TokenNotFoundException if the token is missing, unknown or already used
     * @throws local.socialnetwork.shared.exception.TokenExpiredException  if the token has expired
     */
    AuthTokens refresh(String rawRefreshToken);
    void logout(UUID userId);
}
