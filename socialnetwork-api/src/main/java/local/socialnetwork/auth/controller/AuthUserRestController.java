package local.socialnetwork.auth.controller;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Operation;

import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;

import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.servlet.http.HttpServletRequest;

import jakarta.validation.Valid;

import local.socialnetwork.auth.dto.AuthTokens;

import local.socialnetwork.auth.dto.http.request.LoginRequest;
import local.socialnetwork.auth.dto.http.request.VerifyRequest;
import local.socialnetwork.auth.dto.http.request.RegisterRequest;
import local.socialnetwork.auth.dto.http.request.DeleteAccountRequest;
import local.socialnetwork.auth.dto.http.request.ChangePasswordRequest;
import local.socialnetwork.auth.dto.http.request.ResendVerificationRequest;

import local.socialnetwork.auth.dto.http.response.TokenResponse;

import local.socialnetwork.auth.service.AuthAccountService;
import local.socialnetwork.auth.service.AuthSessionService;
import local.socialnetwork.auth.service.AuthRegistrationService;

import local.socialnetwork.core.config.security.principal.UserPrincipal;

import local.socialnetwork.shared.dto.response.ApiResponseDto;

import local.socialnetwork.shared.constant.VersionApi;

import lombok.RequiredArgsConstructor;

import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;

import org.springframework.security.core.annotation.AuthenticationPrincipal;

import org.springframework.validation.annotation.Validated;

import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;

import org.springframework.web.util.WebUtils;

/**
 * REST controller for authentication and account lifecycle operations.
 * Public endpoints are explicitly permitted in {@code SecurityConfig}.
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping(VersionApi.API_V1 + "/auth")
@Tag(name = "Auth", description = "Authentication and authorization endpoints")
public class AuthUserRestController {

    private final AuthSessionService sessionService;
    private final AuthAccountService accountService;
    private final AuthRegistrationService registrationService;
    private final RefreshTokenCookies refreshTokenCookies;

    /**
     * Registers a new user account and triggers email verification.
     */
    @Operation(summary = "Register a new user")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "User registered — verification email sent"),
            @ApiResponse(responseCode = "400", description = "Validation error"),
            @ApiResponse(responseCode = "409", description = "Username or email already exists"),
            @ApiResponse(responseCode = "503", description = "Email delivery failed")
    })
    @PostMapping(value = "/register", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponseDto<Void> register(@RequestBody @Valid RegisterRequest request) {
        registrationService.register(request);
        return ApiResponseDto.buildSuccessResponse(null);
    }

    /**
     * Verifies the user's email address using the token delivered via email. A POST rather than a GET
     * because it changes state: email scanners and link previews follow GET links automatically and
     * would otherwise use up the single-use token before the user clicks it. The emailed link opens
     * the frontend's /verify page, which submits the token here.
     */
    @Operation(summary = "Verify email address")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Email verified — account activated"),
            @ApiResponse(responseCode = "400", description = "Validation error"),
            @ApiResponse(responseCode = "404", description = "Token not found"),
            @ApiResponse(responseCode = "410", description = "Token expired or already used")
    })
    @PostMapping(value = "/verify", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ApiResponseDto<Void> verify(@RequestBody @Valid VerifyRequest request) {
        registrationService.verify(request);
        return ApiResponseDto.buildSuccessResponse(null);
    }

    /**
     * Authenticates a user. Returns the access token in the body and sets the refresh token as an
     * HttpOnly cookie, so it is never readable by scripts.
     */
    @Operation(summary = "Login")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Authenticated successfully"),
            @ApiResponse(responseCode = "400", description = "Validation error"),
            @ApiResponse(responseCode = "401", description = "Invalid credentials"),
            @ApiResponse(responseCode = "403", description = "Account not verified"),
            @ApiResponse(responseCode = "429", description = "Too many failed login attempts — retry after the Retry-After header duration")
    })
    @PostMapping(value = "/login", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponseDto<TokenResponse>> login(@RequestBody @Valid LoginRequest request,
                                                               HttpServletRequest httpRequest) {
        return withRefreshCookie(sessionService.login(request, httpRequest.getRemoteAddr()));
    }

    /**
     * Rotates the refresh token from the HttpOnly cookie: returns a new access token and replaces the cookie.
     * <p>
     * Still requires a JSON content type although there is no body: browsers cannot send that cross-site
     * without a CORS preflight, which only the allowed origins pass. Together with the cookie's SameSite
     * attribute this keeps other sites from triggering a rotation.
     */
    @Operation(summary = "Refresh access token")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Tokens refreshed — new refresh token cookie set"),
            @ApiResponse(responseCode = "404", description = "Refresh token cookie missing, unknown or already used"),
            @ApiResponse(responseCode = "410", description = "Refresh token expired")
    })
    @PostMapping(value = "/refresh", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponseDto<TokenResponse>> refresh(HttpServletRequest httpRequest) {
        var cookie = WebUtils.getCookie(httpRequest, refreshTokenCookies.name());
        return withRefreshCookie(sessionService.refresh(cookie == null ? null : cookie.getValue()));
    }

    /**
     * Invalidates all refresh tokens for the authenticated user, logging out all sessions.
     */
    @Operation(summary = "Logout — invalidate all sessions", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Logged out successfully"),
            @ApiResponse(responseCode = "401", description = "Not authenticated")
    })
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@AuthenticationPrincipal UserPrincipal principal) {
        sessionService.logout(principal.getId());
        return noContentClearingRefreshCookie();
    }

    /**
     * Re-sends the verification email for an unverified account.
     * Always returns 200 regardless of whether the email is registered or already verified,
     * to prevent account enumeration.
     */
    @Operation(summary = "Resend verification email")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Request accepted — if the email is registered and unverified, a verification email has been sent"),
            @ApiResponse(responseCode = "400", description = "Validation error"),
            @ApiResponse(responseCode = "503", description = "Email delivery failed")
    })
    @PostMapping(value = "/resend-verification", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ApiResponseDto<Void> resendVerification(@RequestBody @Valid ResendVerificationRequest request) {
        registrationService.resendVerification(request);
        return ApiResponseDto.buildSuccessResponse(null);
    }

    /**
     * Changes the password for the currently authenticated user.
     * All existing sessions are invalidated after a successful change.
     */
    @Operation(summary = "Change password", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Password changed — all sessions invalidated"),
            @ApiResponse(responseCode = "400", description = "Validation error or wrong current password"),
            @ApiResponse(responseCode = "401", description = "Not authenticated")
    })
    @PutMapping(value = "/password", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> changePassword(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody @Valid ChangePasswordRequest request) {
        accountService.changePassword(principal.getId(), request);
        return noContentClearingRefreshCookie();
    }

    /**
     * Permanently deletes the authenticated user's account and all associated data.
     * Password confirmation is required.
     */
    @Operation(summary = "Delete account", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Account deleted"),
            @ApiResponse(responseCode = "400", description = "Validation error or wrong password"),
            @ApiResponse(responseCode = "401", description = "Not authenticated")
    })
    @DeleteMapping(value = "/account", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> deleteAccount(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody @Valid DeleteAccountRequest request) {
        accountService.deleteAccount(principal.getId(), request);
        return noContentClearingRefreshCookie();
    }

    private ResponseEntity<ApiResponseDto<TokenResponse>> withRefreshCookie(AuthTokens tokens) {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookies.issue(tokens).toString())
                .body(ApiResponseDto.buildSuccessResponse(new TokenResponse(tokens.accessToken(), tokens.accessTokenExpiresIn())));
    }

    /**
     * For operations that end every session of the user: the browser's refresh cookie is now useless, so drop it.
     */
    private ResponseEntity<Void> noContentClearingRefreshCookie() {
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookies.clear().toString())
                .build();
    }

}
