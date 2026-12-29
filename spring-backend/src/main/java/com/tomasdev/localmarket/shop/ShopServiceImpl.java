package com.tomasdev.localmarket.shop;

import com.tomasdev.localmarket.auth.dto.ShopRegisterDTO;
import com.tomasdev.localmarket.exceptions.ResourceNotFoundException;
import com.tomasdev.localmarket.exceptions.ServiceException;
import com.tomasdev.localmarket.home.dto.HomeShopDTO;
import com.tomasdev.localmarket.users.User;
import com.tomasdev.localmarket.users.UserRepository;
import com.tomasdev.localmarket.users.UserService;
import com.tomasdev.localmarket.users.UserServiceImpl;
import com.tomasdev.localmarket.utils.StringUtils;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bson.types.ObjectId;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@AllArgsConstructor
public class ShopServiceImpl implements ShopService {

    private final ModelMapper mapper;
    private final ShopRepository repository;
    private final UserRepository userRepository;
    private final MongoTemplate mongoTemplate;

    @Override
    public HomeShopDTO findBySeName(String seName) {
        Shop shop = repository.findBySeName(seName).orElseThrow(
                () -> new ResourceNotFoundException("Ups! Shop no encontrado."));
        return toHomeShop(shop);
    }

    @Override
    public Page<HomeShopDTO> findAllShops(int page, int size) {
        PageRequest pageable = PageRequest.of(page, size);
        Page<Shop> shopsPage = repository.findAll(pageable);

        List<HomeShopDTO> homeShopDTOS = shopsPage.getContent()
                                            .stream()
                                            .map(this::toHomeShop)
                                            .toList();
        return new PageImpl<>(homeShopDTOS, pageable, shopsPage.getTotalElements());
    }

    @Override
    public Shop saveShop(ShopRegisterDTO registerDTO, String ownerId) {

        if (ownerId == null) {
            throw new ServiceException("Missing user id for shop creation.");
        }

        Shop shopBD = mapper.map(registerDTO, Shop.class);

        shopBD.setSeName(StringUtils.normalizeToSearch(shopBD.getName()));
        shopBD.setOwnerId(ownerId);

        shopBD = repository.save(shopBD);

        Integer transaction1 = userRepository.findAndUpdateShopIdById(shopBD.getOwnerId(), shopBD.getId());
        Integer transaction2 = userRepository.findAndUpdateRoleById(shopBD.getOwnerId(), "OWNER");

        if (transaction1 + transaction2 <= 1) {
            throw new ServiceException("Error actualizando shop y rol de usuario.");
        }

        return shopBD;
    }

    @Override
    public void addProductById(String id, String productId) {
        Query query = new Query(Criteria.where("_id").is(id));
        Update update = new Update().push("products", new ObjectId(productId));
        mongoTemplate.updateFirst(query, update, Shop.class);
    }

    @Override
    public void removeProductById(String id, String productId) {
        Query query = new Query(Criteria.where("_id").is(id));
        mongoTemplate.updateFirst(query, new Update().pull("products", new ObjectId(productId)), Shop.class);
    }

    private HomeShopDTO toHomeShop(Shop shop) {
        HomeShopDTO dto = mapper.map(shop, HomeShopDTO.class);
        dto.setShopId(shop.getId());
        return dto;
    }

}
