package com.tomasdev.localmarket.orders;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ShopOrderFilterRepository {

    /**
     * Busca órdenes, de la más reciente a la más antigua. Los filtros nulos o vacíos se ignoran.
     */
    Page<ShopOrder> findAllFiltered(String customerId, String shopId, Pageable pageable);
}
