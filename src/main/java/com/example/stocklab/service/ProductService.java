package com.example.stocklab.service;

import com.example.stocklab.domain.Product;
import com.example.stocklab.repository.ProductRepository;
import java.util.List;
import java.util.NoSuchElementException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ProductService {

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Transactional
    public Product create(String name, int stock) {
        return productRepository.save(new Product(name, stock));
    }

    public Product get(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("상품 없음: " + id));
    }

    public List<Product> list() {
        return productRepository.findAll();
    }

    @Transactional
    public Product update(Long id, String name, int stock) {
        Product product = get(id);
        product.change(name, stock);
        return product;
    }

    @Transactional
    public void delete(Long id) {
        productRepository.deleteById(id);
    }
}
