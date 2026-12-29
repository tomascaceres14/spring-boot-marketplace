package com.tomasdev.localmarket.shop;

import com.tomasdev.localmarket.auth.dto.ShopRegisterDTO;
import com.tomasdev.localmarket.orders.ShopOrder;
import com.tomasdev.localmarket.orders.ShopOrderService;
import com.tomasdev.localmarket.product.CreateProductDTO;
import com.tomasdev.localmarket.product.Product;
import com.tomasdev.localmarket.product.ProductService;
import com.tomasdev.localmarket.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/shops")
@RequiredArgsConstructor
@SecurityRequirement(name = "User Auth")
public class ShopController {

    private final ShopService service;
    private final ProductService productService;
    private final ShopOrderService orderService;

    @PostMapping
    public ResponseEntity<Shop> saveShop(@RequestBody @Valid ShopRegisterDTO shopDTO,
                                         @AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok(service.saveShop(shopDTO, user.userId()));
    }

    @PostMapping("/products")
    public ResponseEntity<Product> saveProduct(@Validated(CreateProductDTO.OnCreate.class) @RequestPart CreateProductDTO product,
                                                @RequestPart(required = false) List<MultipartFile> images,
                                                @AuthenticationPrincipal AuthenticatedUser user) {
        log.info("[ /admin/products - POST ]");

        return ResponseEntity
                .status(org.springframework.http.HttpStatus.CREATED)
                .body(productService.saveProduct(product, images, user.shopId()));
    }

    @PutMapping("/products/{id}")
    public ResponseEntity<Product> updateProductById(@PathVariable String id,
                                                     @Valid @RequestPart CreateProductDTO product,
                                                     @AuthenticationPrincipal AuthenticatedUser user) {
        log.info("[ /admin/products/id - PUT ]");
        return ResponseEntity.status(org.springframework.http.HttpStatus.CREATED)
                .body(productService.updateShopProduct(id, user.shopId(), product));
    }

    @DeleteMapping("/products/{id}")
    public ResponseEntity<String> deleteProductById(@PathVariable String id,
                                                    @AuthenticationPrincipal AuthenticatedUser user) {
        log.info("[ /admin/products/id - DELETE ]");
        return ResponseEntity.ok(productService.deleteShopProduct(id, user.shopId()));
    }

    @GetMapping("/orders")
    public ResponseEntity<Page<ShopOrder>> findAllOrdersByShop(@RequestParam(required = false, defaultValue = "") String customerId,
                                                         @RequestParam(required = false, defaultValue = "0") Integer page,
                                                         @AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok(orderService.findAllOrdersByShop(user.shopId(), customerId, page));
    }
}
