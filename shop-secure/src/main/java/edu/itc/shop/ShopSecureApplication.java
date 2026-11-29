package edu.itc.shop;

import java.math.BigDecimal;
import java.util.List;

import edu.itc.shop.domain.Product;
import edu.itc.shop.repository.ProductRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class ShopSecureApplication {

	public static void main(String[] args) {
		SpringApplication.run(ShopSecureApplication.class, args);
	}

	@Bean
	CommandLineRunner seedProducts(ProductRepository products) {
		return args -> {
			if (products.count() == 0) {
				products.saveAll(List.of(
						new Product("USB-C cable", new BigDecimal("7.90"), 25),
						new Product("Laptop stand", new BigDecimal("29.90"), 12),
						new Product("Wireless keyboard", new BigDecimal("39.90"), 8)));
			}
		};
	}

}
