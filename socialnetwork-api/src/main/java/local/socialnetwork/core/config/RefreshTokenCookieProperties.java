package local.socialnetwork.core.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import org.springframework.boot.context.properties.ConfigurationProperties;

import org.springframework.validation.annotation.Validated;

/**
 * Immutable refresh-token cookie configuration bound from the
 * {@code socialnetwork.security.refresh-cookie} namespace.
 *
 * @param name     cookie name
 * @param path     path the browser sends the cookie to; limited to the auth endpoints that read it
 * @param secure   whether the cookie is HTTPS-only (browsers also accept it on {@code http://localhost})
 * @param sameSite {@code Strict}, {@code Lax} or {@code None}; {@code None} (which requires {@code secure})
 *                 is only needed when the frontend and API are on different sites
 */
@Validated
@ConfigurationProperties(prefix = "socialnetwork.security.refresh-cookie")
public record RefreshTokenCookieProperties(
        @NotBlank String name,
        @NotBlank String path,
        boolean secure,
        @NotBlank @Pattern(regexp = "Strict|Lax|None") String sameSite) {
}
