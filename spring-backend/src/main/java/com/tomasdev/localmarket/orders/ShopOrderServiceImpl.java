package com.tomasdev.localmarket.orders;

import com.tomasdev.localmarket.cart.Cart;
import com.tomasdev.localmarket.cart.CartItem;
import com.tomasdev.localmarket.cart.CartService;
import com.tomasdev.localmarket.exceptions.ServiceException;
import com.tomasdev.localmarket.product.ProductService;
import com.tomasdev.localmarket.users.User;
import com.tomasdev.localmarket.users.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ShopOrderServiceImpl implements ShopOrderService {

    private final CartService cartService;
    private final ProductService productService;
    private final UserService customerService;
    private final ShopOrderRepository repository;

    public Map<String, List<CartItem>> groupItemsByShopId(List<CartItem> items) {
        return items.stream().collect(Collectors.groupingBy(CartItem::getShopId));
    }

    public Double totalPricePerShop(Map<String, List<CartItem>> items, String shopId) {

        Double totalPrice = 0.0;

        for (Map.Entry<String, List<CartItem>> entry : items.entrySet()) {
            String key = entry.getKey();
            List<CartItem> itemsList = entry.getValue();

            if (key.equals(shopId)) {
                for (CartItem cartItem : itemsList) {
                    totalPrice += cartItem.getItemPrice() * cartItem.getQuantity();
                }
            }
        }

        return totalPrice;
    }

    @Override
    public List<ShopOrder> createOrder(String customerId, String cartId) {
        Cart cart = cartService.findCartById(cartId);

        if (cart.getItems().isEmpty()) {
            throw new ServiceException("El carrito está vacío.");
        }

        User user = customerService.findById(customerId);
        Map<String, List<CartItem>> itemsByShop = groupItemsByShopId(cart.getItems());

        List<CartItem> reserved = new ArrayList<>();
        List<ShopOrder> orders = new ArrayList<>();
        try {
            cart.getItems().forEach(item -> {
                productService.reduceStock(item.getProductId(), item.getQuantity());
                reserved.add(item);
            });
            itemsByShop.forEach((shopId, items) -> orders.add(repository.save(new ShopOrder(
                    customerId, shopId, items, totalPricePerShop(itemsByShop, shopId),
                    user.getAddress(), "CASH", "REGULAR"))));
        } catch (RuntimeException e) {
            // Sin transacciones en MongoDB: deshacemos lo hecho hasta el fallo
            repository.deleteAll(orders);
            reserved.forEach(item -> productService.restoreStock(item.getProductId(), item.getQuantity()));
            throw e;
        }

        cartService.clearCart(cartId);
        return orders;
    }

    @Override
    public Page<ShopOrder> filterOrders(String customerId, String shopId, int page, int size) {
        PageRequest pageable = PageRequest.of(page, size);
        return repository.findAllFiltered(customerId, shopId, pageable);
    }

    @Override
    public Page<ShopOrder> findAllOrdersByShop(String shopId, String customerId, Integer page) {
        PageRequest pageable = PageRequest.of(page, 10);
        return repository.findAllFiltered(customerId, shopId, pageable);
    }

    @Override
    public Page<ShopOrder> findAllOrdersByCustomer(String customerId, String shopId, Integer page) {
        PageRequest pageable = PageRequest.of(page, 10);
        return repository.findAllFiltered(customerId, shopId, pageable);
    }

    @Override
    public String deleteOrderById(String id) {
        repository.deleteById(id);
        return "Orden id " + id + " eliminada";
    }
}
