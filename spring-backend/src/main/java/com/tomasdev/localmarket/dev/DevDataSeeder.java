package com.tomasdev.localmarket.dev;

import com.mongodb.ConnectionString;
import com.tomasdev.localmarket.auth.dto.ShopRegisterDTO;
import com.tomasdev.localmarket.auth.dto.UserRegisterDTO;
import com.tomasdev.localmarket.cart.CartItemDTO;
import com.tomasdev.localmarket.cart.CartService;
import com.tomasdev.localmarket.orders.ShopOrderService;
import com.tomasdev.localmarket.product.CreateProductDTO;
import com.tomasdev.localmarket.product.ProductService;
import com.tomasdev.localmarket.product.categories.Category;
import com.tomasdev.localmarket.security.Roles;
import com.tomasdev.localmarket.shop.ShopService;
import com.tomasdev.localmarket.users.Address;
import com.tomasdev.localmarket.users.User;
import com.tomasdev.localmarket.users.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.mongo.MongoConnectionDetails;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.IndexOperations;
import org.springframework.data.mongodb.core.index.IndexResolver;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

/**
 * Solo con el perfil "dev": en cada arranque BORRA la base de datos y carga datos de prueba.
 * Usa los servicios reales, de modo que los datos siempre siguen el modelo y las reglas actuales.
 */
@Slf4j
@Component
@Profile("dev")
@RequiredArgsConstructor
public class DevDataSeeder implements ApplicationRunner {

    public static final String PASSWORD = "localmarket";
    private static final Set<String> LOCAL_HOSTS = Set.of("localhost", "127.0.0.1");

    private final MongoConnectionDetails connection;
    private final MongoTemplate mongo;
    private final UserService userService;
    private final ShopService shopService;
    private final ProductService productService;
    private final CartService cartService;
    private final ShopOrderService orderService;

    @Override
    public void run(ApplicationArguments args) throws IOException {
        requireLocalDatabase(connection.getConnectionString());
        reset();
        loadCategories();
        loadMarketplace();
        log.info("[ Dev data loaded. Password for every account: {} ]", PASSWORD);
    }

    static void requireLocalDatabase(ConnectionString connection) {
        boolean local = !connection.isSrvProtocol() && connection.getHosts().stream()
                .allMatch(host -> LOCAL_HOSTS.contains(host.split(":")[0]));
        if (!local) {
            throw new IllegalStateException("The dev profile erases the database, so it only runs against localhost. Hosts: "
                    + connection.getHosts());
        }
    }

    private void reset() {
        mongo.getDb().drop();

        // Al borrar la base de datos se pierden los índices que Spring creó al arrancar
        IndexResolver resolver = IndexResolver.create(mongo.getConverter().getMappingContext());
        mongo.getConverter().getMappingContext().getPersistentEntities().stream()
                .filter(entity -> entity.isAnnotationPresent(org.springframework.data.mongodb.core.mapping.Document.class))
                .forEach(entity -> {
                    IndexOperations indexes = mongo.indexOps(entity.getType());
                    resolver.resolveIndexFor(entity.getTypeInformation()).forEach(indexes::ensureIndex);
                });
    }

    private void loadCategories() throws IOException {
        String json = new ClassPathResource("dev/categories.json").getContentAsString(StandardCharsets.UTF_8);
        List<Document> categories = Document.parse("{\"categories\":" + json + "}").getList("categories", Document.class);
        mongo.getCollection(mongo.getCollectionName(Category.class)).insertMany(categories);
    }

    private void loadMarketplace() {
        User admin = user("Alicia", "Admin", "admin@localmarket.test");
        userService.updateRoleById(admin.getId(), Roles.ADMIN);

        String garden = shop(user("Olga", "Verde", "olga@localmarket.test"),
                "Jardín de Olga", "Plantas, herramientas y muebles de exterior", "#2E7D32");
        String mower = product(garden, "Cortacésped eléctrico", "A001", 189.90, 8);
        String hose = product(garden, "Manguera extensible 20 m", "A001", 24.50, 40);
        String chair = product(garden, "Silla de jardín plegable", "A001", 35, 24);
        product(garden, "Maceta de barro grande", "A001", 12.75, 60);
        product(garden, "Tijeras de podar", "A001", 18.20, 30);
        product(garden, "Piscina desmontable", "A001B004", 249, 0); // sin stock

        String food = shop(user("Oscar", "Sabor", "oscar@localmarket.test"),
                "La Despensa de Oscar", "Productos artesanos de la zona", "#C62828");
        String oil = product(food, "Aceite de oliva virgen extra 1 L", "A002", 11.90, 100);
        String cheese = product(food, "Queso curado de oveja", "A002", 16.40, 35);
        String honey = product(food, "Miel de romero", "A002", 8.50, 50);
        product(food, "Café de tueste natural 500 g", "A002", 9.95, 70);
        product(food, "Mermelada de higos", "A002", 4.80, 45);
        product(food, "Vino tinto crianza", "A002", 13.60, 60);
        product(food, "Pienso para perros 10 kg", "A004", 32.90, 20);

        String office = shop(user("Oriol", "Papel", "oriol@localmarket.test"),
                "Papelería Oriol", "Material escolar, de oficina y deporte", "#1565C0");
        String notebook = product(office, "Cuaderno A5 punteado", "A005", 6.90, 150);
        String pen = product(office, "Pluma estilográfica", "A005", 28, 25);
        product(office, "Agenda semanal", "A005", 14.50, 40);
        product(office, "Lámpara de escritorio", "A005", 39.90, 15);
        product(office, "Mochila escolar", "A005", 44, 18);
        String ball = product(office, "Balón de baloncesto", "A003", 21.30, 22);
        product(office, "Esterilla de yoga", "A003", 19.90, 3);

        User carla = user("Carla", "Compras", "carla@localmarket.test");
        buy(carla, List.of(item(mower, 1), item(hose, 2), item(oil, 3)));   // 2 shops
        buy(carla, List.of(item(notebook, 5)));
        fillCart(carla, List.of(item(cheese, 1), item(ball, 1)));

        User cesar = user("César", "Cliente", "cesar@localmarket.test");
        buy(cesar, List.of(item(chair, 4), item(honey, 2), item(pen, 1)));  // 3 shops

        User clara = user("Clara", "Cesta", "clara@localmarket.test");
        fillCart(clara, List.of(item(chair, 2), item(oil, 1)));

        user("Cris", "Nueva", "cris@localmarket.test"); // sin actividad

        User blocked = user("Bruno", "Bloqueado", "bruno@localmarket.test");
        userService.updateStatusById(blocked.getId(), User.BLOCKED);
    }

    private User user(String firstName, String lastName, String email) {
        return userService.register(UserRegisterDTO.builder()
                .firstName(firstName).lastName(lastName).email(email).password(PASSWORD)
                .username(firstName).phoneNumber("+34600000000")
                .address(Address.builder().street("Calle Mayor").buildingNumber("1").city("Madrid")
                        .country("España").zipCode("28013").build())
                .build());
    }

    private String shop(User owner, String name, String description, String color) {
        ShopRegisterDTO shop = new ShopRegisterDTO();
        shop.setName(name);
        shop.setDescription(description);
        shop.setPrimaryColor(color);
        return shopService.saveShop(shop, owner.getId()).getId();
    }

    private String product(String shopId, String title, String category, double price, int stock) {
        CreateProductDTO product = new CreateProductDTO();
        product.setTitle(title);
        product.setDescription(title + ". Producto de prueba.");
        product.setCategoryId(category);
        product.setPrice(price);
        product.setStock(stock);
        return productService.saveProduct(product, null, shopId).getProductId();
    }

    private static CartItemDTO item(String productId, int quantity) {
        return new CartItemDTO(productId, quantity);
    }

    private void fillCart(User user, List<CartItemDTO> items) {
        items.forEach(item -> cartService.addItemToCart(item, user.getCartId()));
    }

    private void buy(User user, List<CartItemDTO> items) {
        fillCart(user, items);
        orderService.createOrder(user.getId(), user.getCartId());
    }
}
