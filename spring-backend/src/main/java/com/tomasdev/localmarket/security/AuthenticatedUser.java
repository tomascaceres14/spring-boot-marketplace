package com.tomasdev.localmarket.security;

import com.tomasdev.localmarket.users.User;

/**
 * Usuario autenticado de la petición actual, leído de la base de datos en cada petición.
 * Se obtiene en los controladores con {@code @AuthenticationPrincipal}.
 */
public record AuthenticatedUser(String userId, String email, String role, String cartId, String shopId) {

    public static AuthenticatedUser from(User user) {
        return new AuthenticatedUser(user.getId(), user.getEmail(), user.getRole(), user.getCartId(), user.getShopId());
    }
}
