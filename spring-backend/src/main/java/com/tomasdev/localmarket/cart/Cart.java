package com.tomasdev.localmarket.cart;

import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@Data
@Document( value = "users_carts")
public class Cart {

    @Id
    private String cartId;
    private List<CartItem> items;
    private Double totalPrice;
    private String customerId;
    private Date createdAt;
    private Date updatedAt;

    public Cart(String customerId) {
        this.totalPrice = 0.0;
        this.updatedAt = new Date();
        this.items = new ArrayList<>();
        this.customerId = customerId;
    }

    public void addItemToCart(CartItem item) {
        boolean isPresent = false;

        for (CartItem i: items) {
            if (i.getProductId().equals(item.getProductId())) {
                i.setItemPrice(item.getItemPrice());
                i.setQuantity(i.getQuantity() + item.getQuantity());
                isPresent = true;
                break;
            }
        }

        if (!isPresent) {
            items.add(item);
        }

        updateTotal();
        updatedAt = new Date();
    }

    public void deleteItemFromCart(String productId, boolean unit) {

        for (int i = 0; i < items.size(); i++) {

            CartItem item = items.get(i);

            if (item.getProductId().equals(productId)) {
                if (unit && item.getQuantity() > 1) {
                    item.setQuantity(item.getQuantity()-1);
                } else {
                    items.remove(i);
                }
                break;

            }
        }

        updateTotal();
        updatedAt = new Date();
    }

    public void clearCart() {
        items.clear();
        totalPrice = 0.0;
        updatedAt = new Date();
    }

    private void updateTotal() {
        totalPrice = items.stream().mapToDouble(i -> i.getItemPrice() * i.getQuantity()).sum();
    }
}
