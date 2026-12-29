package com.tomasdev.localmarket.orders;

import org.springframework.data.domain.Page;

import java.util.List;

public interface ShopOrderService {
    List<ShopOrder> createOrder(String customerId, String cartId);
    Page<ShopOrder> filterOrders(String customerId, String shopId, int page, int size);
    Page<ShopOrder> findAllOrdersByShop(String shopId, String customerId, Integer page);
    Page<ShopOrder> findAllOrdersByCustomer(String customerId, String shopId, Integer page);

    String deleteOrderById(String id);
}
