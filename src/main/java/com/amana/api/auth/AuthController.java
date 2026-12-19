package com.amana.api.auth;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.amana.api.auth.AuthDtos.AuthResponse;
import com.amana.api.auth.AuthDtos.GoogleSignInRequest;
import com.amana.api.auth.AuthDtos.LoginRequest;
import com.amana.api.auth.AuthDtos.PasswordChange;
import com.amana.api.auth.AuthDtos.ProfileUpdate;
import com.amana.api.auth.AuthDtos.RegisterRequest;
import com.amana.api.auth.AuthDtos.UserResponse;
import com.amana.api.security.CurrentUser;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService auth;
    private final CurrentUser currentUser;

    public AuthController(AuthService auth, CurrentUser currentUser) {
        this.auth = auth;
        this.currentUser = currentUser;
    }

    /** Employer sign-up. Returns a token so the user is signed in straight away. */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest req) {
        return auth.register(req);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest req) {
        return auth.login(req);
    }

    /** Sign in or sign up with Google. Send the ID token from the Google button. */
    @PostMapping("/google")
    public AuthResponse google(@Valid @RequestBody GoogleSignInRequest req) {
        return auth.googleSignIn(req);
    }

    @GetMapping("/me")
    public UserResponse me() {
        return auth.me(currentUser.id());
    }

    /** Update name, phone or business name, such as adding a phone after Google sign-up. */
    @PatchMapping("/me")
    public UserResponse updateMe(@Valid @RequestBody ProfileUpdate req) {
        return auth.updateMe(currentUser.id(), req);
    }

    /** Change or set a password, e.g. an operator replacing the temporary one. */
    @PostMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@Valid @RequestBody PasswordChange req) {
        auth.changePassword(currentUser.id(), req);
    }
}
