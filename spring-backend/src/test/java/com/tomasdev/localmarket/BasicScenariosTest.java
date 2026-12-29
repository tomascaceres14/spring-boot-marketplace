package com.tomasdev.localmarket;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class BasicScenariosTest extends AbstractIntegrationTest {

    @Test
    void registeredUserCanLogInAndUseTheirAccount() throws Exception {
        register("ana@test.com");
        Tokens tokens = login("ana@test.com");

        get("/users/cart", tokens.access())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.customerId").value(user("ana@test.com").getId()));
    }

    @Test
    void wrongPasswordIsRejected() throws Exception {
        register("ana@test.com");
        post("/auth/login", null, Map.of("email", "ana@test.com", "password", "other")).andExpect(status().isBadRequest());
    }

    @Test
    void refreshReturnsWorkingTokens() throws Exception {
        Tokens first = register("ana@test.com");
        Tokens second = tokens(post("/auth/refresh-token", first.refresh(), null).andExpect(status().isOk()));
        get("/users/cart", second.access()).andExpect(status().isOk());
    }

    @Test
    void logoutRevokesTheToken() throws Exception {
        Tokens tokens = register("ana@test.com");
        get("/users/cart", tokens.access()).andExpect(status().isOk());
        post("/auth/logout", tokens.access(), null).andExpect(status().isResetContent());
        get("/users/cart", tokens.access()).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/home/products", "/home/products/search", "/home/shops", "/home/categories"})
    void catalogIsPublic(String path) throws Exception {
        get(path, null).andExpect(status().isOk());
    }

    @Test
    void customerBuysFromAShopAndBothSidesSeeTheOrder() throws Exception {
        Tokens owner = registerOwner("owner@test.com", "Green Garden");
        String productId = createProduct(owner.access(), "Lawn mower", 100, 5);

        get("/home/shops/green-garden", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shopId").value(user("owner@test.com").getShopId()))
                .andExpect(jsonPath("$.products[0].productId").value(productId));

        Tokens buyer = register("buyer@test.com");
        addToCart(buyer.access(), productId, 2);
        post("/users/orders", buyer.access(), null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].totalPrice").value(200.0));

        String buyerId = user("buyer@test.com").getId();
        get("/users/orders", buyer.access()).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
        get("/shops/orders", owner.access()).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].customerId").value(buyerId));
        get("/users/cart", buyer.access()).andExpect(jsonPath("$.items").isEmpty());
        assertThat(body(get("/home/products/" + productId, null)).get("stock").asInt()).isEqualTo(3);
    }
}
