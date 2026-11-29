package edu.itc.shop.service;

import java.math.BigDecimal;
import java.util.List;

import edu.itc.shop.domain.Product;
import edu.itc.shop.repository.ProductRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductService {

	private final ProductRepository products;

	public ProductService(ProductRepository products) {
		this.products = products;
	}

	public List<Product> all() {
		return products.findAll(Sort.by("id"));
	}

	public Product get(long id) {
		return products.findById(id).orElseThrow(() -> new ProductNotFoundException(id));
	}

	public Product create(String name, BigDecimal price, int stock) {
		return products.save(new Product(name, price, stock));
	}

	@Transactional
	public void delete(long id) {
		products.delete(get(id));
	}
}
