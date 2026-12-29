package com.tomasdev.localmarket.security;

import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTCreator;
import com.auth0.jwt.algorithms.Algorithm;
import com.tomasdev.localmarket.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TokenSecurityTest extends AbstractIntegrationTest {

    @Value("${application.security.jwt.secret-key}")
    private String secret;

    private JWTCreator.Builder token(String type, Instant expiresAt) {
        return JWT.create().withClaim("type", type).withClaim("userId", user("ana@test.com").getId())
                .withClaim("version", 0).withExpiresAt(expiresAt);
    }

    private void assertAccessRejected(String token) throws Exception {
        get("/users/cart", token).andExpect(status().isUnauthorized());
    }

    private void assertRefreshRejected(String token) throws Exception {
        post("/auth/refresh-token", token, null).andExpect(status().isUnauthorized());
    }

    @Test
    void forgedTokensAreRejected() throws Exception {
        register("ana@test.com");
        Instant later = Instant.now().plusSeconds(600);
        Algorithm wrongKey = Algorithm.HMAC256("attacker-key");

        // Control: the same token with the right key works, so the rejections are caused by the signature
        get("/users/cart", token("access", later).sign(Algorithm.HMAC256(secret))).andExpect(status().isOk());

        assertAccessRejected(token("access", later).sign(wrongKey));
        assertRefreshRejected(token("refresh", later).sign(wrongKey));
        assertAccessRejected(token("access", later).sign(Algorithm.none()));
        assertRefreshRejected(token("refresh", later).sign(Algorithm.none()));
    }

    @Test
    void expiredAndMalformedTokensAreRejected() throws Exception {
        register("ana@test.com");
        Instant past = Instant.now().minusSeconds(60);
        assertAccessRejected(token("access", past).sign(Algorithm.HMAC256(secret)));
        assertRefreshRejected(token("refresh", past).sign(Algorithm.HMAC256(secret)));
        assertAccessRejected("junk");
        assertRefreshRejected("junk");
        mvc.perform(MockMvcRequestBuilders.get("/api/v1/users/cart").header(HttpHeaders.AUTHORIZATION, "Basic abc"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void accessAndRefreshTokensAreNotInterchangeable() throws Exception {
        Tokens tokens = register("ana@test.com");
        assertAccessRejected(tokens.refresh());
        assertRefreshRejected(tokens.access());
    }

    @Test
    void refreshTokenWorksOnlyOnce() throws Exception {
        Tokens tokens = register("ana@test.com");
        post("/auth/refresh-token", tokens.refresh(), null).andExpect(status().isOk());
        assertRefreshRejected(tokens.refresh());
    }

    @Test
    void logoutRevokesBothTokensButNotOtherSessions() throws Exception {
        Tokens phone = register("ana@test.com");
        Tokens laptop = login("ana@test.com");

        post("/auth/logout", phone.access(), Map.of("refreshToken", phone.refresh())).andExpect(status().isResetContent());

        assertAccessRejected(phone.access());
        assertRefreshRejected(phone.refresh());
        get("/users/cart", laptop.access()).andExpect(status().isOk());
    }

    @Test
    void logoutRejectsAnotherUsersRefreshToken() throws Exception {
        Tokens ana = register("ana@test.com");
        Tokens eve = register("eve@test.com");
        post("/auth/logout", eve.access(), Map.of("refreshToken", ana.refresh())).andExpect(status().isUnauthorized());
        post("/auth/refresh-token", ana.refresh(), null).andExpect(status().isOk());
    }

    @Test
    void changingThePasswordEndsEverySession() throws Exception {
        Tokens phone = register("ana@test.com");
        Tokens laptop = login("ana@test.com");
        Tokens someoneElse = register("eve@test.com");

        // A failed attempt must not close anything
        post("/users/password", phone.access(), Map.of("currentPassword", "wrong", "newPassword", "new-password",
                "repeatedPassword", "new-password")).andExpect(status().isBadRequest());
        get("/users/cart", laptop.access()).andExpect(status().isOk());

        post("/users/password", phone.access(), Map.of("currentPassword", PASSWORD, "newPassword", "new-password",
                "repeatedPassword", "new-password")).andExpect(status().isResetContent());

        for (Tokens old : List.of(phone, laptop)) {
            assertAccessRejected(old.access());
            assertRefreshRejected(old.refresh());
        }
        Tokens fresh = tokens(post("/auth/login", null, Map.of("email", "ana@test.com", "password", "new-password")));
        get("/users/cart", fresh.access()).andExpect(status().isOk());
        post("/auth/refresh-token", fresh.refresh(), null).andExpect(status().isOk());
        get("/users/cart", someoneElse.access()).andExpect(status().isOk());
    }

    @Test
    void tokenOfADeletedUserIsRejected() throws Exception {
        Tokens tokens = register("ana@test.com");
        users.deleteAll();
        assertAccessRejected(tokens.access());
        assertRefreshRejected(tokens.refresh());
    }

    @Test
    void blacklistDoesNotStoreUsableTokens() throws Exception {
        Tokens tokens = register("ana@test.com");
        post("/auth/logout", tokens.access(), null);
        assertThat(blacklist.findAll()).singleElement()
                .satisfies(entry -> assertThat(entry.getTokenHash()).hasSize(64).isNotEqualTo(tokens.access()));
    }
}
