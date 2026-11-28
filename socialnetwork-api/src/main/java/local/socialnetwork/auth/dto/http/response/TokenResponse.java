package local.socialnetwork.auth.dto.http.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Response body returned after a successful login or token refresh. The refresh token is not part of
 * the body: it is set as an HttpOnly cookie so that scripts (and therefore XSS) cannot read it.
 *
 * @param accessToken signed JWT for authenticating API requests
 * @param expiresIn   access-token lifetime in seconds
 */
@Schema(description = "Access token; the refresh token is set as an HttpOnly cookie")
public record TokenResponse(
        @Schema(description = "JWT access token") String accessToken,
        @Schema(description = "Access token lifetime in seconds") long expiresIn) {
}
