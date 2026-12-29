package com.tomasdev.localmarket.shop;

import com.tomasdev.localmarket.auth.dto.ShopRegisterDTO;
import com.tomasdev.localmarket.home.dto.HomeShopDTO;
import org.springframework.data.domain.Page;

public interface ShopService {
    HomeShopDTO findBySeName(String name);
    Page<HomeShopDTO> findAllShops(int page, int size);
    Shop saveShop(ShopRegisterDTO shop, String userId);
    void addProductById(String id, String productId);
    void removeProductById(String id, String productId);
}
