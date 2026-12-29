package com.tomasdev.localmarket;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomasdev.localmarket.images.AmazonS3Service;
import com.tomasdev.localmarket.security.jwt.TokenBlacklistRepository;
import com.tomasdev.localmarket.users.User;
import com.tomasdev.localmarket.users.UserRepository;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.testcontainers.containers.MongoDBContainer;

import java.util.Map;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Starts the whole application against a throwaway MongoDB. Requests go through the real security chain,
 * and tokens are always obtained from the real endpoints.
 */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class AbstractIntegrationTest {

    protected static final String PASSWORD = "test-password";

    // Shared by every test class and removed by Testcontainers when the JVM exits
    @ServiceConnection
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:8.0");

    static {
        MONGO.start();
    }

    @Autowired protected MockMvc mvc;
    @Autowired protected ObjectMapper json;
    @Autowired protected MongoTemplate mongo;
    @Autowired protected UserRepository users;
    @Autowired protected TokenBlacklistRepository blacklist;
    @MockBean protected AmazonS3Service s3;

    @BeforeEach
    void cleanDatabases() {
        // Deletes documents instead of dropping collections, so the indexes survive
        mongo.getCollectionNames().forEach(name -> mongo.getCollection(name).deleteMany(new Document()));
        blacklist.deleteAll();
    }

    protected record Tokens(String access, String refresh) {}

    protected ResultActions call(HttpMethod method, String path, String token, Object body) throws Exception {
        MockHttpServletRequestBuilder request = MockMvcRequestBuilders.request(method, "/api/v1" + path);
        if (token != null) request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        if (body != null) request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        return mvc.perform(request);
    }

    protected ResultActions get(String path, String token) throws Exception {
        return call(HttpMethod.GET, path, token, null);
    }

    protected ResultActions post(String path, String token, Object body) throws Exception {
        return call(HttpMethod.POST, path, token, body);
    }

    protected ResultActions delete(String path, String token) throws Exception {
        return call(HttpMethod.DELETE, path, token, null);
    }

    protected ResultActions sendProduct(HttpMethod method, String path, String token, Map<String, ?> product,
                                        MockMultipartFile... images) throws Exception {
        var request = MockMvcRequestBuilders.multipart(method, "/api/v1" + path)
                .file(new MockMultipartFile("product", "", MediaType.APPLICATION_JSON_VALUE, json.writeValueAsBytes(product)));
        for (MockMultipartFile image : images) request.file(image);
        if (token != null) request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        return mvc.perform(request);
    }

    protected JsonNode body(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsByteArray());
    }

    protected static Map<String, Object> registration(String email) {
        return Map.of("firstName", "Test", "lastName", "User", "email", email, "password", PASSWORD,
                "username", "test", "phoneNumber", "+34600000000",
                "address", Map.of("street", "Calle Mayor", "buildingNumber", "1", "city", "Madrid"));
    }

    protected Tokens tokens(ResultActions result) throws Exception {
        JsonNode body = body(result);
        return new Tokens(body.get("accessToken").asText(), body.get("refreshToken").asText());
    }

    protected Tokens register(String email) throws Exception {
        return tokens(post("/auth/register", null, registration(email)).andExpect(status().isCreated()));
    }

    protected Tokens login(String email) throws Exception {
        return tokens(post("/auth/login", null, Map.of("email", email, "password", PASSWORD)).andExpect(status().isOk()));
    }

    protected Tokens registerAdmin(String email) throws Exception {
        register(email);
        User user = users.findByEmail(email).orElseThrow();
        user.setRole("ADMIN");
        users.save(user);
        return login(email);
    }

    /** Registers a user, opens a shop and returns tokens issued after the shop exists. */
    protected Tokens registerOwner(String email, String shopName) throws Exception {
        Tokens tokens = register(email);
        post("/shops", tokens.access(), Map.of("name", shopName)).andExpect(status().isOk());
        return login(email);
    }

    protected String createProduct(String ownerToken, String title, double price, int stock) throws Exception {
        return body(sendProduct(HttpMethod.POST, "/shops/products", ownerToken,
                Map.of("title", title, "price", price, "stock", stock, "categoryId", "A001"))
                .andExpect(status().isCreated())).get("productId").asText();
    }

    protected void addToCart(String token, String productId, int quantity) throws Exception {
        post("/users/cart", token, Map.of("productId", productId, "quantity", quantity)).andExpect(status().isOk());
    }

    protected User user(String email) {
        return users.findByEmail(email).orElseThrow();
    }
}
