package com.tomasdev.localmarket.orders;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.util.StringUtils;

import java.util.List;

@RequiredArgsConstructor
public class ShopOrderFilterRepositoryImpl implements ShopOrderFilterRepository {

    private final MongoTemplate mongoTemplate;

    @Override
    public Page<ShopOrder> findAllFiltered(String customerId, String shopId, Pageable pageable) {
        Query filter = new Query();
        if (StringUtils.hasText(customerId)) filter.addCriteria(Criteria.where("customerId").is(customerId));
        if (StringUtils.hasText(shopId)) filter.addCriteria(Criteria.where("shopId").is(shopId));

        Query page = Query.of(filter).with(pageable).with(Sort.by(Sort.Direction.DESC, "createdAt", "_id"));
        List<ShopOrder> orders = mongoTemplate.find(page, ShopOrder.class);

        return PageableExecutionUtils.getPage(orders, pageable, () -> mongoTemplate.count(filter, ShopOrder.class));
    }
}
