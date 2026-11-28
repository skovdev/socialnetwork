package local.socialnetwork.auth.controller;

import local.socialnetwork.BaseIntegrationTest;

import local.socialnetwork.auth.dto.http.request.LoginRequest;
import local.socialnetwork.auth.dto.http.request.VerifyRequest;
import local.socialnetwork.auth.dto.http.request.RegisterRequest;

import local.socialnetwork.auth.entity.AuthUser;
import local.socialnetwork.auth.entity.AuthStatus;
import local.socialnetwork.auth.entity.AuthUserRole;
import local.socialnetwork.auth.entity.AuthEmailVerificationToken;

import local.socialnetwork.auth.repository.AuthUserRepository;

import local.socialnetwork.auth.service.TokenService;

import local.socialnetwork.profiles.entity.UserProfile;

import local.socialnetwork.profiles.repository.UserProfileRepository;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

import org.springframework.http.MediaType;

import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Set;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import static org.assertj.core.api.Assertions.assertThat;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

class AuthUserRestControllerIT extends BaseIntegrationTest {

    private static final String BASE_URL = "/api/v1/auth";

    @Autowired
    private AuthUserRepository authUserRepository;

    @Autowired
    private UserProfileRepository userProfileRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private TokenService tokenService;

    @Test
    void register_withValidData_returns201() throws Exception {
        var request = new RegisterRequest(
                "Jane", "Doe", "janedoe", "jane@example.com",
                "Test@Password1", null, LocalDate.of(1995, 6, 15));

        mockMvc.perform(post(BASE_URL + "/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.message").value("Request was successful"));
    }

    @Test
    void register_withDuplicateUsername_returns409WithProblemJson() throws Exception {
        createActiveUser("existinguser", "existing@example.com");

        var request = new RegisterRequest(
                "John", "Smith", "existinguser", "other@example.com",
                "Test@Password1", null, LocalDate.of(1990, 1, 1));

        mockMvc.perform(post(BASE_URL + "/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.errorCode").value("USERNAME_ALREADY_EXISTS"));
    }

    @Test
    void register_withInvalidEmail_returns400WithProblemJson() throws Exception {
        var request = new RegisterRequest(
                "John", "Smith", "jsmith", "not-an-email",
                "Secret1234", null, LocalDate.of(1990, 1, 1));

        mockMvc.perform(post(BASE_URL + "/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors").isArray());
    }

    @Test
    void login_twiceInARow_succeedsBothTimes() throws Exception {
        // Spring Security erases the password of the principal it authenticated; the cached principal
        // must survive that, or the second login within the cache TTL fails with 401.
        createActiveUser("repeatuser", "repeat@example.com");
        var body = objectMapper.writeValueAsString(new LoginRequest("repeatuser", "Secret1234"));

        for (int i = 0; i < 2; i++) {
            mockMvc.perform(post(BASE_URL + "/login").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void login_withValidCredentials_returns200WithTokens() throws Exception {
        createActiveUser("loginuser", "login@example.com");

        var request = new LoginRequest("loginuser", "Secret1234");

        mockMvc.perform(post(BASE_URL + "/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty());
    }

    @Test
    void login_withInvalidPassword_returns401WithProblemJson() throws Exception {
        createActiveUser("loginuser2", "login2@example.com");

        var request = new LoginRequest("loginuser2", "WrongPassword");

        mockMvc.perform(post(BASE_URL + "/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("INVALID_CREDENTIALS"));
    }

    @Test
    void login_afterExceedingFailedAttemptLimit_returns429WithRetryAfter() throws Exception {
        createActiveUser("loginuser3", "login3@example.com");
        var badRequest = new LoginRequest("loginuser3", "WrongPassword");

        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post(BASE_URL + "/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(badRequest)))
                    .andExpect(status().isUnauthorized());
        }

        mockMvc.perform(post(BASE_URL + "/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badRequest)))
                .andExpect(status().isTooManyRequests())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("TOO_MANY_LOGIN_ATTEMPTS"))
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    void login_afterSuccessfulLogin_resetsFailedAttemptCounter() throws Exception {
        createActiveUser("loginuser4", "login4@example.com");
        var badRequest = new LoginRequest("loginuser4", "WrongPassword");
        var goodRequest = new LoginRequest("loginuser4", "Secret1234");

        for (int i = 0; i < 4; i++) {
            mockMvc.perform(post(BASE_URL + "/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(badRequest)))
                    .andExpect(status().isUnauthorized());
        }

        mockMvc.perform(post(BASE_URL + "/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(goodRequest)))
                .andExpect(status().isOk());

        mockMvc.perform(post(BASE_URL + "/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badRequest)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void verify_withValidToken_activatesAccountAndReturns200() throws Exception {
        var user = createUser("pending", "pending@example.com", AuthStatus.PENDING_VERIFICATION);
        var token = issueVerificationToken(user, Instant.now().plus(Duration.ofHours(1)), null);

        performVerify(token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Request was successful"));

        assertThat(authUserRepository.findById(user.getId()).orElseThrow().getAuthStatus()).isEqualTo(AuthStatus.ACTIVE);
    }

    @Test
    void verify_withUnknownToken_returns404() throws Exception {
        performVerify("does-not-exist")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("TOKEN_NOT_FOUND"));
    }

    @Test
    void verify_withExpiredToken_returns410() throws Exception {
        var user = createUser("expired", "expired@example.com", AuthStatus.PENDING_VERIFICATION);
        var token = issueVerificationToken(user, Instant.now().minus(Duration.ofMinutes(1)), null);

        performVerify(token)
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.errorCode").value("TOKEN_EXPIRED"));
    }

    @Test
    void verify_withAlreadyUsedToken_returns410() throws Exception {
        var user = createUser("used", "used@example.com", AuthStatus.ACTIVE);
        var token = issueVerificationToken(user, Instant.now().plus(Duration.ofHours(1)), Instant.now());

        performVerify(token)
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.errorCode").value("TOKEN_ALREADY_USED"));
    }

    @Test
    void verify_withBlankToken_returns400() throws Exception {
        performVerify(" ").andExpect(status().isBadRequest());
    }

    @Test
    void verify_viaGet_doesNotActivateAccount() throws Exception {
        // Email scanners and link previews issue GETs; they must not be able to use up the token.
        var user = createUser("scanned", "scanned@example.com", AuthStatus.PENDING_VERIFICATION);
        var token = issueVerificationToken(user, Instant.now().plus(Duration.ofHours(1)), null);

        mockMvc.perform(get(BASE_URL + "/verify").param("token", token))
                .andExpect(status().is4xxClientError());

        assertThat(authUserRepository.findById(user.getId()).orElseThrow().getAuthStatus())
                .isEqualTo(AuthStatus.PENDING_VERIFICATION);
    }

    private org.springframework.test.web.servlet.ResultActions performVerify(String token) throws Exception {
        return mockMvc.perform(post(BASE_URL + "/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new VerifyRequest(token))));
    }

    private String issueVerificationToken(AuthUser user, Instant expiresAt, Instant usedAt) {
        var rawToken = tokenService.generateAuthToken();
        var emailToken = new AuthEmailVerificationToken();
        emailToken.setToken(tokenService.hashToken(rawToken));
        emailToken.setAuthUser(user);
        emailToken.setExpiresAt(expiresAt);
        emailToken.setUsedAt(usedAt);
        tokenService.save(emailToken);
        return rawToken;
    }

    private void createActiveUser(String username, String email) {
        createUser(username, email, AuthStatus.ACTIVE);
    }

    private AuthUser createUser(String username, String email, AuthStatus status) {
        var authUser = new AuthUser();
        authUser.setEmail(email);
        authUser.setPasswordHash(passwordEncoder.encode("Secret1234"));
        authUser.setAuthStatus(status);

        var role = new AuthUserRole();
        role.setAuthority("ROLE_USER");
        role.setAuthUser(authUser);
        authUser.setAuthUserRoles(Set.of(role));

        var profile = new UserProfile();
        profile.setUsername(username);
        profile.setFirstName("Test");
        profile.setLastName("User");
        profile.setDisplayName("Test User");
        profile.setBirthDate(LocalDate.of(1990, 1, 1));
        profile.setAuthUser(authUser);
        authUser.setUserProfile(profile);

        return authUserRepository.save(authUser);
    }
}
