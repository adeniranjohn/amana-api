package com.amana.api.user;

import com.amana.api.common.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "app_user")
@Getter
@Setter
@NoArgsConstructor
public class User extends BaseEntity {

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Column(nullable = false, unique = true)
    private String email;

    /** Null for a Google account until the user adds it. Needed before requesting a worker. */
    private String phone;

    /** Null for accounts that only sign in with Google. */
    @Column(name = "password_hash")
    private String passwordHash;

    /** Google's stable user id (the ID token's "sub"), once the account has signed in with Google. */
    @Column(name = "google_subject", unique = true)
    private String googleSubject;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    /** Set for shops, estates and companies; empty for a home. */
    @Column(name = "business_name")
    private String businessName;

    /** A deactivated account cannot sign in, and its existing sign-ins stop working at once. */
    @Column(nullable = false)
    private boolean active = true;
}
