package com.tomasdev.localmarket.product;

import org.springframework.data.domain.Page;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface ProductService {

    Product findProductById(String id);
    Page<Product> findAllProducts(int page, int size);
    Product saveProduct(CreateProductDTO productDTO, List<MultipartFile> images, String shopId);
    Product updateShopProduct(String id, String shopId, CreateProductDTO product);
    Page<Product> filterProducts(String name, String categoryId,  int page, int size);
    String deleteShopProduct(String id, String shopId);
    String deleteProductById(String id);
    void reduceStock(String productId, int quantity);
    void restoreStock(String productId, int quantity);
}
