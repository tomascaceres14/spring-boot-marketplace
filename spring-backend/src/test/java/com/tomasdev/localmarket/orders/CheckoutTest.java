package com.tomasdev.localmarket.orders;

import com.fasterxml.jackson.databind.JsonNode;
import com.tomasdev.localmarket.AbstractIntegrationTest;
import com.tomasdev.localmarket.product.Product;
import com.tomasdev.localmarket.product.ProductService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Query;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CheckoutTest extends AbstractIntegrationTest {

    @Autowired private ProductService productService;

    private String garden;
    private String books;
    private String buyer;
    private String plant;
    private String novel;

    @BeforeEach
    void setUp() throws Exception {
        garden = registerOwner("garden@test.com", "Garden").access();
        books = registerOwner("books@test.com", "Books").access();
        buyer = register("buyer@test.com").access();
        plant = createProduct(garden, "Plant", 10, 5);
        novel = createProduct(books, "Novel", 15, 5);
    }

    private int stock(String productId) {
        return mongo.findById(productId, Product.class).getStock();
    }

    @Test
    void cartWithSeveralShopsBecomesOneOrderPerShop() throws Exception {
        addToCart(buyer, plant, 2);
        addToCart(buyer, novel, 1);

        JsonNode orders = body(post("/users/orders", buyer, null).andExpect(status().isCreated()));

        assertThat(orders).hasSize(2);
        assertThat(orders.findValuesAsText("totalPrice")).containsExactlyInAnyOrder("20.0", "15.0");
        get("/shops/orders", garden).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].items[0].productId").value(plant))
                .andExpect(jsonPath("$.content[0].shippingAddress.city").value("Madrid"));
        get("/shops/orders", books).andExpect(jsonPath("$.totalElements").value(1));
        assertThat(List.of(stock(plant), stock(novel))).containsExactly(3, 4);
    }

    @Test
    void emptyCartCannotBeCheckedOut() throws Exception {
        post("/users/orders", buyer, null).andExpect(status().isBadRequest());
    }

    @Test
    void failedCheckoutChangesNothing() throws Exception {
        addToCart(buyer, plant, 2);
        addToCart(buyer, novel, 5);
        productService.reduceStock(novel, 1); // someone else buys one first

        post("/users/orders", buyer, null).andExpect(status().isBadRequest());

        assertThat(List.of(stock(plant), stock(novel))).containsExactly(5, 4);
        assertThat(mongo.count(new Query(), ShopOrder.class)).isZero();
        get("/users/cart", buyer).andExpect(jsonPath("$.items.length()").value(2));
    }

    @Test
    void simultaneousPurchasesNeverOversell() {
        long sold = IntStream.range(0, 20).parallel().filter(i -> {
            try {
                productService.reduceStock(plant, 1);
                return true;
            } catch (RuntimeException e) {
                return false;
            }
        }).count();
        assertThat(sold).isEqualTo(5);
        assertThat(stock(plant)).isZero();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, 6})
    void invalidQuantitiesAreRejected(int quantity) throws Exception {
        post("/users/cart", buyer, Map.of("productId", plant, "quantity", quantity)).andExpect(status().isBadRequest());
    }

    @Test
    void cartItemsCanBeRemovedByUnitOrEntirely() throws Exception {
        addToCart(buyer, plant, 3);
        delete("/users/cart/" + plant + "?unit=true", buyer).andExpect(status().isOk());
        get("/users/cart", buyer).andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.totalPrice").value(20.0));
        delete("/users/cart/" + plant, buyer).andExpect(status().isOk());
        get("/users/cart", buyer).andExpect(jsonPath("$.items").isEmpty());
    }

    @Test
    void ordersAreFilteredPagedAndPrivate() throws Exception {
        String other = register("other@test.com").access();
        for (String token : List.of(buyer, other)) {
            addToCart(token, plant, 1);
            addToCart(token, novel, 1);
            post("/users/orders", token, null).andExpect(status().isCreated());
        }
        String buyerId = user("buyer@test.com").getId();
        String otherId = user("other@test.com").getId();
        String gardenId = user("garden@test.com").getShopId();
        String booksId = user("books@test.com").getShopId();

        get("/users/orders", buyer).andExpect(jsonPath("$.totalElements").value(2));
        get("/users/orders?shopId=" + gardenId, buyer).andExpect(jsonPath("$.totalElements").value(1));
        // Parameters cannot widen the result beyond the caller's own orders
        get("/users/orders?customerId=" + otherId, buyer)
                .andExpect(jsonPath("$.content[0].customerId").value(buyerId))
                .andExpect(jsonPath("$.content[1].customerId").value(buyerId));
        get("/shops/orders", garden).andExpect(jsonPath("$.totalElements").value(2));
        get("/shops/orders?customerId=" + buyerId, garden).andExpect(jsonPath("$.totalElements").value(1));
        get("/shops/orders?shopId=" + booksId, garden)
                .andExpect(jsonPath("$.content[0].shopId").value(gardenId))
                .andExpect(jsonPath("$.content[1].shopId").value(gardenId));

        String admin = registerAdmin("admin@test.com").access();
        get("/admin/orders?size=3", admin).andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.content.length()").value(3));
        get("/admin/orders?size=3&page=1", admin).andExpect(jsonPath("$.content.length()").value(1));
    }
}
