package com.tomasdev.localmarket.users;

import com.tomasdev.localmarket.auth.dto.PasswordChangeDTO;
import com.tomasdev.localmarket.cart.Cart;
import com.tomasdev.localmarket.cart.CartItemDTO;
import com.tomasdev.localmarket.cart.CartService;
import com.tomasdev.localmarket.orders.ShopOrder;
import com.tomasdev.localmarket.orders.ShopOrderService;
import com.tomasdev.localmarket.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.apache.http.HttpStatus;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
@SecurityRequirement(name = "User Auth")
public class UserController {

    private final UserService service;

    private final CartService cartService;
    private final ShopOrderService orderService;

    @PostMapping("/password")
    public ResponseEntity<?> changePassword(@RequestBody @Valid PasswordChangeDTO passwordDTO,
                                            @AuthenticationPrincipal AuthenticatedUser user) {
        service.changePassword(passwordDTO, user.userId());
        return ResponseEntity.status(HttpStatus.SC_RESET_CONTENT).build();
    }

    @GetMapping("/orders")
    public ResponseEntity<Page<ShopOrder>> findAllOrders(@RequestParam(required = false, defaultValue = "") String shopId,
                                                         @RequestParam(required = false, defaultValue = "0") Integer page,
                                                         @AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok(orderService.findAllOrdersByCustomer(user.userId(), shopId, page));
    }

    @PostMapping("/orders")
    public ResponseEntity<List<ShopOrder>> createOrder(@AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.status(org.springframework.http.HttpStatus.CREATED).body(orderService.createOrder(user.userId(), user.cartId()));
    }

    @GetMapping("/cart")
    public ResponseEntity<Cart> findCartById(@AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok(cartService.findCartById(user.cartId()));
    }

    @PostMapping("/cart")
    public ResponseEntity<?> addItemToCart(@RequestBody @Valid CartItemDTO cartItem,
                                           @AuthenticationPrincipal AuthenticatedUser user) {
        cartService.addItemToCart(cartItem, user.cartId());
        return ResponseEntity.status(HttpStatus.SC_OK).build();
    }

    @DeleteMapping("/cart")
    public ResponseEntity<?> clearCart(@AuthenticationPrincipal AuthenticatedUser user) {
        cartService.clearCart(user.cartId());
        return ResponseEntity.status(HttpStatus.SC_OK).build();
    }

    @DeleteMapping("/cart/{productId}")
    public ResponseEntity<?> removeItemFromCart(@PathVariable String productId,
                                                @RequestParam(defaultValue = "false") boolean unit,
                                                @AuthenticationPrincipal AuthenticatedUser user) {
        cartService.removeItemFromCart(productId, unit, user.cartId());
        return ResponseEntity.status(HttpStatus.SC_OK).build();
    }
}
