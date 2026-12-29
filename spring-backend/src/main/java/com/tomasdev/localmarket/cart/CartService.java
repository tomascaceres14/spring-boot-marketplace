package com.tomasdev.localmarket.cart;


public interface CartService {

    String createNewCart(String userId);

    void addItemToCart(CartItemDTO cartItem, String cartId);
    void removeItemFromCart(String productId, boolean unit, String cartId);

    void clearCart(String cartId);

    Cart findCartById(String cartId);
}
