package edu.itc.shop.service;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Service;

import edu.itc.shop.domain.Product;
import edu.itc.shop.repository.ProductRepository;

@Service
public class ProductService {
    private final ProductRepository repository;

    public ProductService(ProductRepository repository) {
        this.repository = repository;
    }

    public List<Product> getAll() {
        return repository.findAll();
    }

    public Product create(String name, BigDecimal price, int stock) {
        return repository.save(new Product(name, price, stock));
    }

    public void delete(Long id) {
        repository.deleteById(id);
    }
}