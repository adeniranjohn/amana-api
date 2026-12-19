package com.amana.api.staff;

import java.time.Instant;

import com.amana.api.user.Role;
import com.amana.api.user.User;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class StaffDtos {

    private StaffDtos() {}

    public record StaffView(Long id, String fullName, String email, String phone, Role role, boolean active,
                            boolean hasPassword, boolean hasGoogle, Instant createdAt) {
        public static StaffView from(User u) {
            return new StaffView(u.getId(), u.getFullName(), u.getEmail(), u.getPhone(), u.getRole(), u.isActive(),
                    u.getPasswordHash() != null, u.getGoogleSubject() != null, u.getCreatedAt());
        }
    }

    public record OperatorCreate(
            @NotBlank @Size(max = 200) String fullName,
            @NotBlank @Email String email,
            @Pattern(regexp = "^\\+?[0-9 ]{10,16}$", message = "must be a phone number") String phone) {}

    /**
     * @param temporaryPassword shown once, so the manager can pass it on if the email did not arrive
     * @param emailSent         whether the welcome email with the password went out
     */
    public record OperatorCreated(StaffView operator, String temporaryPassword, boolean emailSent) {}
}
