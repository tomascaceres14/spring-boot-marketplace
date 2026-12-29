package com.tomasdev.localmarket.cart;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CartUnitTest {

    private final Cart cart = new Cart("customer");

    private static CartItem item(String id, double price, int quantity) {
        CartItem item = new CartItem();
        item.setProductId(id);
        item.setItemPrice(price);
        item.setQuantity(quantity);
        return item;
    }

    @Test
    void addingTheSameProductIncreasesItsQuantity() {
        cart.addItemToCart(item("a", 10, 1));
        cart.addItemToCart(item("a", 10, 2));
        cart.addItemToCart(item("b", 5, 1));
        assertThat(cart.getItems()).extracting(CartItem::getQuantity).containsExactly(3, 1);
        assertThat(cart.getTotalPrice()).isEqualTo(35);
    }

    @Test
    void aPriceChangeAppliesToTheWholeLine() {
        cart.addItemToCart(item("a", 10, 1));
        cart.addItemToCart(item("a", 12, 1));
        assertThat(cart.getTotalPrice()).isEqualTo(24);
        cart.deleteItemFromCart("a", false);
        assertThat(cart.getTotalPrice()).isZero();
    }

    @Test
    void removingTheLastUnitRemovesTheLine() {
        cart.addItemToCart(item("a", 10, 2));
        cart.deleteItemFromCart("a", true);
        assertThat(cart.getTotalPrice()).isEqualTo(10);
        cart.deleteItemFromCart("a", true);
        assertThat(cart.getItems()).isEmpty();
    }

    @Test
    void removingAnUnknownProductChangesNothing() {
        cart.addItemToCart(item("a", 10, 2));
        cart.deleteItemFromCart("b", false);
        assertThat(cart.getTotalPrice()).isEqualTo(20);
    }

    @Test
    void clearingEmptiesTheCart() {
        cart.addItemToCart(item("a", 10, 2));
        cart.clearCart();
        assertThat(cart.getItems()).isEmpty();
        assertThat(cart.getTotalPrice()).isZero();
    }
}
