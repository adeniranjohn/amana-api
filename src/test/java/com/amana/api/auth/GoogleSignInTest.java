package com.amana.api.auth;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.amana.api.auth.GoogleTokenVerifier.GoogleUser;
import com.amana.api.common.Errors.UnauthorizedException;
import com.jayway.jsonpath.JsonPath;

/** Google's token check is mocked; everything after it runs for real. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class GoogleSignInTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    GoogleTokenVerifier google;

    @Test
    void newGoogleUserSignsUpThenAddsPhoneBeforeRequesting() throws Exception {
        when(google.verify(eq("token-new"))).thenReturn(new GoogleUser("g-new", "kemi@gmail.com", true, "Kemi Adebayo"));

        String body = signIn("token-new")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.fullName").value("Kemi Adebayo"))
                .andExpect(jsonPath("$.user.role").value("EMPLOYER"))
                .andExpect(jsonPath("$.user.profileComplete").value(false))
                .andExpect(jsonPath("$.user.hasPassword").value(false))
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(body, "$.token");
        int userId = JsonPath.read(body, "$.user.id");

        String request = "{\"jobType\":\"COOK\",\"area\":\"Yaba\",\"schedule\":\"Weekdays\",\"plan\":\"FIND\"}";
        mvc.perform(json(post("/api/hire-requests"), token, request))
                .andExpect(status().isUnprocessableContent());

        mvc.perform(json(patch("/api/auth/me"), token, "{\"phone\":\"08031112222\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profileComplete").value(true));

        mvc.perform(json(post("/api/hire-requests"), token, request)).andExpect(status().isCreated());

        // Signing in again returns the same account.
        signIn("token-new").andExpect(jsonPath("$.user.id").value(userId));

        // A Google-only account has no password to sign in with.
        mvc.perform(json(post("/api/auth/login"), null, "{\"email\":\"kemi@gmail.com\",\"password\":\"anything1\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void existingPasswordAccountIsLinkedByVerifiedEmail() throws Exception {
        String body = mvc.perform(json(post("/api/auth/register"), null,
                        "{\"fullName\":\"Bayo\",\"email\":\"bayo@example.com\",\"phone\":\"08030000009\",\"password\":\"password123\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int userId = JsonPath.read(body, "$.user.id");

        when(google.verify(eq("token-bayo"))).thenReturn(new GoogleUser("g-bayo", "bayo@example.com", true, "Bayo O"));
        signIn("token-bayo")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.id").value(userId))
                .andExpect(jsonPath("$.user.hasGoogle").value(true))
                .andExpect(jsonPath("$.user.hasPassword").value(true))
                .andExpect(jsonPath("$.user.fullName").value("Bayo"));
    }

    @Test
    void unverifiedEmailAndBadTokensAreRefused() throws Exception {
        when(google.verify(eq("token-unverified")))
                .thenReturn(new GoogleUser("g-unv", "someone@example.com", false, "Someone"));
        signIn("token-unverified").andExpect(status().isUnauthorized());

        when(google.verify(eq("bad"))).thenThrow(new UnauthorizedException("Google sign-in failed or expired. Please try again."));
        signIn("bad")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Google sign-in failed or expired. Please try again."));

        mvc.perform(json(post("/api/auth/google"), null, "{}")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    private org.springframework.test.web.servlet.ResultActions signIn(String idToken) throws Exception {
        return mvc.perform(json(post("/api/auth/google"), null, "{\"idToken\":\"" + idToken + "\"}"));
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder req, String token, String body) {
        if (token != null) req.header("Authorization", "Bearer " + token);
        return req.contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
