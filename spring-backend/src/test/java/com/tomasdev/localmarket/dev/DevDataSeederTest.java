package com.tomasdev.localmarket.dev;

import com.tomasdev.localmarket.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.index.IndexInfo;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ActiveProfiles({"test", "dev"})
class DevDataSeederTest extends AbstractIntegrationTest {

    @Autowired private DevDataSeeder seeder;

    private Map<String, Long> counts() {
        Map<String, Long> counts = new TreeMap<>();
        mongo.getCollectionNames().forEach(name -> counts.put(name, mongo.getCollection(name).countDocuments()));
        return counts;
    }

    @Test
    void everyRunLeavesTheSameFreshData() throws Exception {
        seeder.run(null);
        Map<String, Long> first = counts();
        register("handmade@test.com");
        seeder.run(null);

        assertThat(counts()).isEqualTo(first).containsAllEntriesOf(Map.of(
                "users", 9L, "shops", 3L, "products", 20L, "orders", 6L, "categories", 58L));
        assertThat(users.findByEmail("handmade@test.com")).isEmpty();
        assertThat(uniqueFields("users")).contains("email");
        assertThat(uniqueFields("shops")).contains("name", "seName");
    }

    private List<String> uniqueFields(String collection) {
        return mongo.indexOps(collection).getIndexInfo().stream().filter(IndexInfo::isUnique)
                .flatMap(index -> index.getIndexFields().stream()).map(field -> field.getKey()).toList();
    }

    @Test
    void seededAccountsHaveTheirRoles() throws Exception {
        seeder.run(null);
        get("/admin/customers", seededLogin("admin")).andExpect(status().isOk());
        get("/shops/orders", seededLogin("olga")).andExpect(jsonPath("$.totalElements").value(2));
        get("/users/orders", seededLogin("carla")).andExpect(jsonPath("$.totalElements").value(3));
        post("/auth/login", null, Map.of("email", "bruno@localmarket.test", "password", DevDataSeeder.PASSWORD))
                .andExpect(status().isUnauthorized());
    }

    private String seededLogin(String name) throws Exception {
        return tokens(post("/auth/login", null, Map.of("email", name + "@localmarket.test", "password", DevDataSeeder.PASSWORD))
                .andExpect(status().isOk())).access();
    }
}
