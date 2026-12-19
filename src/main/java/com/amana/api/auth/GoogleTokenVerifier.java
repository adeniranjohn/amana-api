package com.amana.api.auth;

import java.util.List;
import java.util.Set;

import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.amana.api.common.Errors.BusinessRuleException;
import com.amana.api.common.Errors.UnauthorizedException;
import com.amana.api.config.AmanaProperties;

/**
 * Checks a Google ID token from Google Identity Services (the "Sign in with Google" button):
 * signature against Google's public keys, expiry, issuer, and that it was issued for our client ID.
 */
@Component
public class GoogleTokenVerifier {

    public record GoogleUser(String subject, String email, boolean emailVerified, String name) {}

    private static final String GOOGLE_CERTS = "https://www.googleapis.com/oauth2/v3/certs";
    private static final Set<String> GOOGLE_ISSUERS = Set.of("https://accounts.google.com", "accounts.google.com");

    private final String clientId;
    private volatile JwtDecoder decoder;

    public GoogleTokenVerifier(AmanaProperties props) {
        this.clientId = props.google() == null ? null : props.google().clientId();
    }

    public GoogleUser verify(String idToken) {
        if (!StringUtils.hasText(clientId)) {
            throw new BusinessRuleException("Google sign-in is not set up on this server");
        }
        Jwt jwt;
        try {
            jwt = decoder().decode(idToken);
        } catch (JwtException e) {
            throw new UnauthorizedException("Google sign-in failed or expired. Please try again.");
        }
        String email = jwt.getClaimAsString("email");
        if (!StringUtils.hasText(email)) {
            throw new UnauthorizedException("Your Google account did not share an email address");
        }
        return new GoogleUser(
                jwt.getSubject(),
                email.toLowerCase(),
                Boolean.TRUE.equals(jwt.getClaimAsBoolean("email_verified")),
                jwt.getClaimAsString("name"));
    }

    /** Built on first use, so the app starts without reaching Google. Google's keys are cached by Nimbus. */
    private JwtDecoder decoder() {
        if (decoder == null) {
            synchronized (this) {
                if (decoder == null) {
                    NimbusJwtDecoder d = NimbusJwtDecoder.withJwkSetUri(GOOGLE_CERTS).build();
                    d.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                            JwtValidators.createDefault(),
                            new JwtClaimValidator<Object>(JwtClaimNames.ISS,
                                    iss -> iss != null && GOOGLE_ISSUERS.contains(iss.toString())),
                            new JwtClaimValidator<List<String>>(JwtClaimNames.AUD,
                                    aud -> aud != null && aud.contains(clientId))));
                    decoder = d;
                }
            }
        }
        return decoder;
    }
}
