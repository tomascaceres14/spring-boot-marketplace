package com.tomasdev.localmarket.auth;

import com.tomasdev.localmarket.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.HashMap;
import java.util.Map;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AccountTest extends AbstractIntegrationTest {

    @Test
    void emailMustBeUnique() throws Exception {
        register("ana@test.com");
        post("/auth/register", null, registration("ana@test.com")).andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @CsvSource({"email,", "email,not-an-email", "password,", "firstName,", "phoneNumber,"})
    void invalidRegistrationsAreRejected(String field, String value) throws Exception {
        Map<String, Object> request = new HashMap<>(registration("ana@test.com"));
        request.put(field, value);
        post("/auth/register", null, request).andExpect(status().isBadRequest());
    }

    @Test
    void validationErrorsListTheProblems() throws Exception {
        post("/auth/login", null, Map.of("email", "")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.length()").value(2));
    }

    private Map<String, String> change(String current, String next, String repeated) {
        return Map.of("currentPassword", current, "newPassword", next, "repeatedPassword", repeated);
    }

    @Test
    void passwordCanBeChanged() throws Exception {
        String token = register("ana@test.com").access();
        // Contains regex characters, which the old comparison interpreted
        String next = "n3w(pass+word";

        post("/users/password", token, change("wrong", next, next)).andExpect(status().isBadRequest());
        post("/users/password", token, change(PASSWORD, next, "other")).andExpect(status().isBadRequest());
        post("/users/password", token, change(PASSWORD, "abc", "...")).andExpect(status().isBadRequest());
        post("/users/password", token, change(PASSWORD, next, next)).andExpect(status().isResetContent());

        post("/auth/login", null, Map.of("email", "ana@test.com", "password", PASSWORD)).andExpect(status().isBadRequest());
        post("/auth/login", null, Map.of("email", "ana@test.com", "password", next)).andExpect(status().isOk());
    }
}
