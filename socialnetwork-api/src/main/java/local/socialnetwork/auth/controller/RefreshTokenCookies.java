package local.socialnetwork.auth.controller;

import local.socialnetwork.auth.dto.AuthTokens;

import local.socialnetwork.core.config.RefreshTokenCookieProperties;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseCookie;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

/**
 * Builds the HttpOnly cookie that carries the refresh token between the browser and the auth endpoints.
 */
@Component
@RequiredArgsConstructor
public class RefreshTokenCookies {

    private final RefreshTokenCookieProperties properties;

    /**
     * The cookie name, for reading it back with {@code @CookieValue}.
     */
    public String name() {
        return properties.name();
    }

    /**
     * A cookie holding {@code tokens}' refresh token that expires together with it.
     */
    public ResponseCookie issue(AuthTokens tokens) {
        var maxAge = Duration.between(Instant.now(), tokens.refreshTokenExpiresAt());
        return base(tokens.refreshToken()).maxAge(maxAge.isNegative() ? Duration.ZERO : maxAge).build();
    }

    /**
     * A cookie that makes the browser delete the refresh token (logout, account deletion, password change).
     */
    public ResponseCookie clear() {
        return base("").maxAge(Duration.ZERO).build();
    }

    private ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(properties.name(), value)
                .httpOnly(true)
                .secure(properties.secure())
                .sameSite(properties.sameSite())
                .path(properties.path());
    }
}
