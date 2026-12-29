package com.tomasdev.localmarket.orders;

import com.tomasdev.localmarket.cart.CartItem;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class OrderTotalsUnitTest {

    private final ShopOrderServiceImpl service = new ShopOrderServiceImpl(null, null, null, null);

    private static CartItem item(String shopId, double price, int quantity) {
        CartItem item = new CartItem();
        item.setShopId(shopId);
        item.setItemPrice(price);
        item.setQuantity(quantity);
        return item;
    }

    @Test
    void groupsItemsAndTotalsByShop() {
        var groups = service.groupItemsByShopId(List.of(item("a", 10, 2), item("b", 7, 1), item("a", 1.5, 2)));
        assertThat(groups).containsOnlyKeys("a", "b");
        assertThat(groups.get("a")).hasSize(2);
        assertThat(service.totalPricePerShop(groups, "a")).isEqualTo(23);
        assertThat(service.totalPricePerShop(groups, "b")).isEqualTo(7);
    }
}
