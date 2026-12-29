package com.tomasdev.localmarket.security;

import com.tomasdev.localmarket.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpMethod;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RoleAccessTest extends AbstractIntegrationTest {

    // Expected status per caller. 400 and 404 mean the role was let through and the request itself was rejected.
    @ParameterizedTest(name = "{0} {1}")
    @CsvSource({
            // method, path,                       none, USER, OWNER, ADMIN
            "GET,    /users/cart,                  401,  200,  200,   200",
            "GET,    /users/orders,                401,  200,  200,   200",
            "POST,   /users/orders,                401,  400,  400,   400",
            "POST,   /users/password,              401,  400,  400,   400",
            "POST,   /shops,                       401,  400,  403,   403",
            "GET,    /shops/orders,                401,  403,  200,   403",
            "DELETE, /shops/products/none,         401,  403,  404,   403",
            "GET,    /professionals/none,          401,  404,  404,   403",
            "GET,    /admin/customers,             401,  403,  403,   200",
            "GET,    /admin/shops,                 401,  403,  403,   200",
            "GET,    /admin/products,              401,  403,  403,   200",
            "GET,    /admin/products/categories,   401,  403,  403,   200",
            "GET,    /admin/orders,                401,  403,  403,   200",
            "DELETE, /admin/orders/none,           401,  403,  403,   200",
            "GET,    /not-a-route,                 401,  403,  403,   403",
    })
    void accessByRole(String method, String path, int none, int asUser, int asOwner, int asAdmin) throws Exception {
        String user = register("user@test.com").access();
        String owner = registerOwner("owner@test.com", "Shop").access();
        String admin = registerAdmin("admin@test.com").access();

        assertThat(new int[]{statusOf(method, path, null), statusOf(method, path, user),
                statusOf(method, path, owner), statusOf(method, path, admin)})
                .containsExactly(none, asUser, asOwner, asAdmin);
    }

    private int statusOf(String method, String path, String token) throws Exception {
        // An empty object makes POST bodies fail validation; other methods ignore it
        Object body = method.equals("POST") ? Map.of() : null;
        return call(HttpMethod.valueOf(method), path, token, body).andReturn().getResponse().getStatus();
    }

    @Test
    void openingAShopGrantsOwnerAccessToTheCurrentToken() throws Exception {
        String token = register("ana@test.com").access();
        get("/shops/orders", token).andExpect(status().isForbidden());
        post("/shops", token, Map.of("name", "Shop")).andExpect(status().isOk());
        get("/shops/orders", token).andExpect(status().isOk());
        get("/users/cart", token).andExpect(status().isOk());
    }

    @Test
    void roleChangeByAdminAppliesToExistingTokens() throws Exception {
        String admin = registerAdmin("admin@test.com").access();
        String second = registerAdmin("second@test.com").access();
        get("/admin/customers", second).andExpect(status().isOk());

        call(HttpMethod.PATCH, "/admin/customers/" + user("second@test.com").getId() + "/role", admin, Map.of("role", "USER"))
                .andExpect(status().isOk());

        get("/admin/customers", second).andExpect(status().isForbidden());
    }

    @Test
    void blockedUserLosesAccessUntilReactivated() throws Exception {
        String admin = registerAdmin("admin@test.com").access();
        Tokens ana = register("ana@test.com");
        String statusPath = "/admin/customers/" + user("ana@test.com").getId() + "/status";
        Map<String, String> credentials = Map.of("email", "ana@test.com", "password", PASSWORD);

        call(HttpMethod.PATCH, statusPath, admin, null).andExpect(status().isOk());
        get("/users/cart", ana.access()).andExpect(status().isUnauthorized());
        post("/auth/login", null, credentials).andExpect(status().isUnauthorized());
        post("/auth/refresh-token", ana.refresh(), null).andExpect(status().isUnauthorized());

        call(HttpMethod.PATCH, statusPath, admin, Map.of("status", 1)).andExpect(status().isOk());
        get("/users/cart", ana.access()).andExpect(status().isOk());
    }

    @Test
    void registrationCannotChooseARole() throws Exception {
        Map<String, Object> request = new HashMap<>(registration("ana@test.com"));
        request.put("role", "ADMIN");
        post("/auth/register", null, request).andExpect(status().isCreated());
        assertThat(user("ana@test.com").getRole()).isEqualTo("USER");
    }

    @Test
    void passwordHashIsNeverReturned() throws Exception {
        String admin = registerAdmin("admin@test.com").access();
        for (String path : new String[]{"/admin/customers", "/admin/customers/admin@test.com"}) {
            String response = get(path, admin).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            assertThat(response).contains("admin@test.com").doesNotContain("password", "$2a$");
        }
    }
}
