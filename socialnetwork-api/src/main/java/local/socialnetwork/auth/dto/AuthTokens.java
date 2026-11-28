package local.socialnetwork.auth.dto;

import java.time.Instant;

/**
 * Tokens issued at login or refresh. Internal to the auth feature: the controller returns the access
 * token in the response body and puts the refresh token in an HttpOnly cookie, so scripts never see it.
 *
 * @param accessToken           signed JWT for authenticating API requests
 * @param refreshToken          raw opaque refresh token (only its hash is stored)
 * @param refreshTokenExpiresAt when the refresh token stops being accepted
 * @param accessTokenExpiresIn  access-token lifetime in seconds
 */
public record AuthTokens(String accessToken, String refreshToken, Instant refreshTokenExpiresAt, long accessTokenExpiresIn) {
}
