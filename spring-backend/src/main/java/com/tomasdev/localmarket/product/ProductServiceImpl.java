package com.tomasdev.localmarket.product;

import com.tomasdev.localmarket.exceptions.ResourceNotFoundException;
import com.tomasdev.localmarket.exceptions.ServiceException;
import com.tomasdev.localmarket.images.AmazonS3Service;
import com.tomasdev.localmarket.shop.ShopService;
import com.tomasdev.localmarket.utils.StringUtils;
import lombok.AllArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import java.util.ArrayList;
import java.util.List;

@Service
@AllArgsConstructor
public class ProductServiceImpl implements ProductService {

    private final ModelMapper mapper;
    private final AmazonS3Service s3Service;
    private final ShopService shopService;
    private final ProductRepository repository;
    private final MongoTemplate mongoTemplate;

    @Override
    public Page<Product> findAllProducts(int page, int size) {
        PageRequest pageable = PageRequest.of(page, size);
        return repository.findAll(pageable);
    }

    @Override
    public Product saveProduct(CreateProductDTO productDTO, List<MultipartFile> images, String shopId) {
        Product product = mapper.map(productDTO, Product.class);
        List<String> imagesUrl = new ArrayList<>();

        if (images != null) {
            if (images.size() > 5) throw new ServiceException("Se ha excedido el máximo de 5 imágenes por producto");

            images.forEach(image -> {
                imagesUrl.add(s3Service.upload(image, "productos"));
            });
            product.setImages(imagesUrl);
        }

        product.setSeTitle(StringUtils.normalizeToSearch(product.getTitle()));
        product.setStatus(1);
        product.setShopId(shopId);
        Product savedProduct = repository.save(product);

        shopService.addProductById(product.getShopId(), savedProduct.getProductId());

        return savedProduct;
    }

    @Override
    public Product findProductById(String id) {
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException("Producto id " + id + " no encontrado"));
    }

    @Override
    public Product updateShopProduct(String id, String shopId, CreateProductDTO product) {
        Product productDB = findShopProduct(id, shopId);

        mapper.map(product, productDB);
        productDB.setSeTitle(StringUtils.normalizeToSearch(productDB.getTitle()));

        return repository.save(productDB);
    }

    @Override
    public String deleteShopProduct(String id, String shopId) {
        findShopProduct(id, shopId);
        return deleteProductById(id);
    }

    @Override
    public String deleteProductById(String id) {
        Product product = findProductById(id);

        if (product.getImages() != null) {
            product.getImages().forEach(image ->
                    s3Service.delete("productos", s3Service.getImageKeyFromUrl(image)));
        }

        repository.deleteById(id);
        shopService.removeProductById(product.getShopId(), id);
        return "Producto id " + id + " eliminado.";
    }

    // Comprueba y descuenta en una sola operación, para no vender de más con compras simultáneas
    @Override
    public void reduceStock(String productId, int quantity) {
        Query enoughStock = new Query(Criteria.where("_id").is(productId).and("stock").gte(quantity));
        if (mongoTemplate.updateFirst(enoughStock, new Update().inc("stock", -quantity), Product.class).getModifiedCount() == 0) {
            throw new ServiceException("Stock insuficiente de " + findProductById(productId).getTitle() + ".");
        }
    }

    @Override
    public void restoreStock(String productId, int quantity) {
        mongoTemplate.updateFirst(new Query(Criteria.where("_id").is(productId)), new Update().inc("stock", quantity), Product.class);
    }

    private Product findShopProduct(String id, String shopId) {
        Product product = findProductById(id);
        if (shopId == null || !shopId.equals(product.getShopId())) {
            throw new AccessDeniedException("El producto pertenece a otro shop.");
        }
        return product;
    }

    @Override
    public Page<Product> filterProducts(String name, String categoryId, int page, int size) {
        PageRequest pageable = PageRequest.of(page, size);
        return repository.filterAllProducts(name, categoryId, pageable);
    }

}
