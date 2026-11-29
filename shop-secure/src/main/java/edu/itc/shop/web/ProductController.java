package edu.itc.shop.web;

import java.net.URI;
import java.util.List;

import edu.itc.shop.domain.Product;
import edu.itc.shop.service.ProductService;
import edu.itc.shop.web.dto.ProductRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
public class ProductController {

	private final ProductService products;

	public ProductController(ProductService products) {
		this.products = products;
	}

	@GetMapping
	public List<Product> all() {
		return products.all();
	}

	@GetMapping("/{id}")
	public Product get(@PathVariable long id) {
		return products.get(id);
	}

	@PostMapping
	public ResponseEntity<Product> create(@Valid @RequestBody ProductRequest request) {
		Product product = products.create(request.name(), request.price(), request.stock());
		return ResponseEntity.created(URI.create("/api/products/" + product.getId())).body(product);
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> delete(@PathVariable long id) {
		products.delete(id);
		return ResponseEntity.noContent().build();
	}
}
