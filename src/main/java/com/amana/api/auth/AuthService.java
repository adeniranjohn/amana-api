package com.amana.api.auth;

import java.time.Instant;
import java.util.List;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.amana.api.auth.AuthDtos.AuthResponse;
import com.amana.api.auth.AuthDtos.GoogleSignInRequest;
import com.amana.api.auth.AuthDtos.LoginRequest;
import com.amana.api.auth.AuthDtos.PasswordChange;
import com.amana.api.auth.AuthDtos.ProfileUpdate;
import com.amana.api.auth.AuthDtos.RegisterRequest;
import com.amana.api.auth.AuthDtos.UserResponse;
import com.amana.api.auth.GoogleTokenVerifier.GoogleUser;
import com.amana.api.common.Errors.BusinessRuleException;
import com.amana.api.common.Errors.ConflictException;
import com.amana.api.common.Errors.NotFoundException;
import com.amana.api.common.Errors.UnauthorizedException;
import com.amana.api.config.AmanaProperties;
import com.amana.api.user.Role;
import com.amana.api.user.User;
import com.amana.api.user.UserRepository;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final AmanaProperties props;
    private final GoogleTokenVerifier google;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, JwtEncoder jwtEncoder,
                       AmanaProperties props, GoogleTokenVerifier google) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.props = props;
        this.google = google;
    }

    /** Self sign-up is for employers only. Operators are added by a platform manager; the first manager at startup. */
    @Transactional
    public AuthResponse register(RegisterRequest req) {
        if (users.existsByEmailIgnoreCase(req.email())) {
            throw new ConflictException("An account with this email already exists");
        }
        User user = new User();
        user.setFullName(req.fullName().trim());
        user.setEmail(req.email().trim().toLowerCase());
        user.setPhone(req.phone().trim());
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setRole(Role.EMPLOYER);
        user.setBusinessName(StringUtils.hasText(req.businessName()) ? req.businessName().trim() : null);
        return issueToken(users.save(user));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest req) {
        User user = users.findByEmailIgnoreCase(req.email().trim())
                .filter(User::isActive)
                .filter(u -> u.getPasswordHash() != null)
                .filter(u -> passwordEncoder.matches(req.password(), u.getPasswordHash()))
                .orElseThrow(() -> new BadCredentialsException("bad credentials"));
        return issueToken(user);
    }

    /**
     * Signs in with a Google ID token. In order: the account already linked to this Google user;
     * else the account with the same email, which gets linked (only if Google has verified the email);
     * else a new employer account, with no password and no phone yet.
     */
    @Transactional
    public AuthResponse googleSignIn(GoogleSignInRequest req) {
        GoogleUser g = google.verify(req.idToken());
        User user = users.findByGoogleSubject(g.subject()).orElseGet(() -> {
            if (!g.emailVerified()) {
                throw new UnauthorizedException("Your Google email address is not verified");
            }
            return users.findByEmailIgnoreCase(g.email())
                    .map(existing -> {
                        existing.setGoogleSubject(g.subject());
                        return existing;
                    })
                    .orElseGet(() -> {
                        User created = new User();
                        created.setEmail(g.email());
                        created.setFullName(StringUtils.hasText(g.name()) ? g.name() : g.email());
                        created.setGoogleSubject(g.subject());
                        created.setRole(Role.EMPLOYER);
                        return users.save(created);
                    });
        });
        if (!user.isActive()) {
            throw new UnauthorizedException("This account has been deactivated. Ask a platform manager.");
        }
        return issueToken(user);
    }

    /** Sets a new password. If the account already has one, the current password must be given. */
    @Transactional
    public void changePassword(Long userId, PasswordChange req) {
        User user = find(userId);
        if (user.getPasswordHash() != null && (req.currentPassword() == null
                || !passwordEncoder.matches(req.currentPassword(), user.getPasswordHash()))) {
            throw new BusinessRuleException("Your current password is wrong");
        }
        user.setPasswordHash(passwordEncoder.encode(req.newPassword()));
    }

    @Transactional(readOnly = true)
    public UserResponse me(Long userId) {
        return UserResponse.from(find(userId));
    }

    @Transactional
    public UserResponse updateMe(Long userId, ProfileUpdate req) {
        User user = find(userId);
        if (StringUtils.hasText(req.fullName())) user.setFullName(req.fullName().trim());
        if (StringUtils.hasText(req.phone())) user.setPhone(req.phone().trim());
        if (req.businessName() != null) {
            user.setBusinessName(StringUtils.hasText(req.businessName()) ? req.businessName().trim() : null);
        }
        return UserResponse.from(user);
    }

    private User find(Long userId) {
        return users.findById(userId).orElseThrow(() -> new NotFoundException("User", userId));
    }

    private AuthResponse issueToken(User user) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(props.jwt().ttl());
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(props.jwt().issuer())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .subject(user.getId().toString())
                .claim("roles", List.of(user.getRole().name()))
                .claim("name", user.getFullName())
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new AuthResponse(token, expiresAt, UserResponse.from(user));
    }
}
