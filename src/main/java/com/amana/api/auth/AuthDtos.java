package com.amana.api.auth;

import java.time.Instant;

import com.amana.api.user.Role;
import com.amana.api.user.User;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {}

    public record RegisterRequest(
            @NotBlank String fullName,
            @NotBlank @Email String email,
            @NotBlank @Pattern(regexp = "^\\+?[0-9 ]{10,16}$", message = "must be a phone number") String phone,
            @NotBlank @Size(min = 8, message = "must be at least 8 characters") String password,
            String businessName) {}

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {}

    /** {@code currentPassword} is needed when the account already has a password. */
    public record PasswordChange(
            String currentPassword,
            @NotBlank @Size(min = 8, message = "must be at least 8 characters") String newPassword) {}

    /** The credential from Google Identity Services: the ID token in the button's callback {@code response.credential}. */
    public record GoogleSignInRequest(@NotBlank String idToken) {}

    /** Fields left null are not changed. */
    public record ProfileUpdate(
            @Size(min = 1) String fullName,
            @Pattern(regexp = "^\\+?[0-9 ]{10,16}$", message = "must be a phone number") String phone,
            String businessName) {}

    /**
     * @param profileComplete false until the user has a phone number (Google accounts start without one);
     *                        the frontend should ask for it before the first hire request
     * @param hasGoogle       the account can sign in with Google
     * @param hasPassword     the account can sign in with a password
     */
    public record UserResponse(Long id, String fullName, String email, String phone, Role role, String businessName,
                               boolean profileComplete, boolean hasGoogle, boolean hasPassword) {
        public static UserResponse from(User u) {
            return new UserResponse(u.getId(), u.getFullName(), u.getEmail(), u.getPhone(), u.getRole(),
                    u.getBusinessName(), u.getPhone() != null, u.getGoogleSubject() != null, u.getPasswordHash() != null);
        }
    }

    public record AuthResponse(String token, Instant expiresAt, UserResponse user) {}
}
