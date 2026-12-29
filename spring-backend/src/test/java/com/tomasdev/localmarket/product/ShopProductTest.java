package com.tomasdev.localmarket.product;

import com.tomasdev.localmarket.AbstractIntegrationTest;
import com.tomasdev.localmarket.shop.Shop;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ShopProductTest extends AbstractIntegrationTest {

    private String owner;
    private String rival;
    private String productId;

    @BeforeEach
    void setUp() throws Exception {
        owner = registerOwner("owner@test.com", "Owner Shop").access();
        rival = registerOwner("rival@test.com", "Rival Shop").access();
        productId = createProduct(owner, "Lamp", 20, 5);
    }

    private Product product() {
        return mongo.findById(productId, Product.class);
    }

    @Test
    void anotherShopCannotEditOrDeleteTheProduct() throws Exception {
        sendProduct(HttpMethod.PUT, "/shops/products/" + productId, rival, Map.of("price", 1)).andExpect(status().isForbidden());
        delete("/shops/products/" + productId, rival).andExpect(status().isForbidden());
        assertThat(product().getPrice()).isEqualTo(20);
    }

    @Test
    void ownerEditsOnlyTheSentFields() throws Exception {
        sendProduct(HttpMethod.PUT, "/shops/products/" + productId, owner, Map.of("title", "Desk Lamp"))
                .andExpect(status().isCreated());
        assertThat(product()).satisfies(p -> {
            assertThat(p.getTitle()).isEqualTo("Desk Lamp");
            assertThat(p.getSeTitle()).isEqualTo("desk-lamp");
            assertThat(p.getPrice()).isEqualTo(20);
            assertThat(p.getStock()).isEqualTo(5);
            assertThat(p.getShopId()).isEqualTo(user("owner@test.com").getShopId());
        });
    }

    @Test
    void deletingAProductAlsoRemovesItFromTheShop() throws Exception {
        assertThat(storedProductReferences()).hasSize(1);
        delete("/shops/products/" + productId, owner).andExpect(status().isOk());
        assertThat(product()).isNull();
        assertThat(storedProductReferences()).isEmpty();
    }

    // Read without mapping, because mapped references to missing products are silently skipped
    private List<Object> storedProductReferences() {
        return mongo.getCollection("shops").find(new Document("name", "Owner Shop")).first().getList("products", Object.class);
    }

    @Test
    void adminCanDeleteAnyProduct() throws Exception {
        delete("/admin/products/" + productId, registerAdmin("admin@test.com").access()).andExpect(status().isResetContent());
        assertThat(product()).isNull();
    }

    @Test
    void clientSuppliedIdsCannotOverwriteExistingRecords() throws Exception {
        sendProduct(HttpMethod.POST, "/shops/products", rival,
                Map.of("productId", productId, "title", "Hijacked", "price", 1, "stock", 1));
        assertThat(product().getTitle()).isEqualTo("Lamp");

        String shopId = user("owner@test.com").getShopId();
        post("/shops", register("eve@test.com").access(), Map.of("id", shopId, "name", "Hijacked"));
        assertThat(mongo.findById(shopId, Shop.class).getName()).isEqualTo("Owner Shop");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"price\":1,\"stock\":1}",
            "{\"title\":\"X\",\"stock\":1}",
            "{\"title\":\"X\",\"price\":-1,\"stock\":1}",
            "{\"title\":\"X\",\"price\":1,\"stock\":-1}"})
    void invalidProductsAreRejected(String product) throws Exception {
        sendProduct(HttpMethod.POST, "/shops/products", owner, json.readValue(product, Map.class))
                .andExpect(status().isBadRequest());
    }

    @Test
    void acceptsFiveImagesAndRejectsSix() throws Exception {
        when(s3.upload(any(), eq("productos"))).thenReturn("https://images.test/productos/a");
        Map<String, Object> data = Map.of("title", "Photo", "price", 1, "stock", 1);

        sendProduct(HttpMethod.POST, "/shops/products", owner, data, images(6)).andExpect(status().isBadRequest());
        verifyNoInteractions(s3);
        sendProduct(HttpMethod.POST, "/shops/products", owner, data, images(5)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.images.length()").value(5));
    }

    private MockMultipartFile[] images(int count) {
        return IntStream.range(0, count)
                .mapToObj(i -> new MockMultipartFile("images", i + ".png", "image/png", new byte[]{1}))
                .toArray(MockMultipartFile[]::new);
    }

    @Test
    void searchFiltersByNameAndCategory() throws Exception {
        createProduct(owner, "Chair", 30, 1);
        get("/home/products/search?name=lam", null).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Lamp"));
        get("/home/products/search?categoryId=A001", null).andExpect(jsonPath("$.totalElements").value(2));
        get("/home/products/search?categoryId=A999", null).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void shopNameMustBeUnique() throws Exception {
        String ana = register("ana@test.com").access();
        post("/shops", ana, Map.of("name", "Owner Shop")).andExpect(status().isConflict());
        assertThat(user("ana@test.com").getRole()).isEqualTo("USER");
    }

    @Test
    void editingACategoryKeepsTheFieldsNotSent() throws Exception {
        String admin = registerAdmin("admin@test.com").access();
        post("/admin/products/categories", admin, Map.of("name", "Garden", "node", "A001")).andExpect(status().isCreated());
        String id = body(get("/admin/products/categories/A001", admin)).get("categoryId").asText();

        call(HttpMethod.PUT, "/admin/products/categories/" + id, admin, Map.of("name", "Patio")).andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryId").value(id))
                .andExpect(jsonPath("$.name").value("Patio"))
                .andExpect(jsonPath("$.node").value("A001"));
    }
}
