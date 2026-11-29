package edu.itc.shop;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import edu.itc.shop.domain.Product;
import edu.itc.shop.domain.Role;
import edu.itc.shop.repository.ProductRepository;
import edu.itc.shop.repository.UserAccountRepository;
import edu.itc.shop.service.AccountService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
@ConfigurationPropertiesScan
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

	@Bean
	CommandLineRunner seedUsers(UserAccountRepository users, AccountService accounts,
			@Value("${shop.seed.admin-password}") String adminPassword,
			@Value("${shop.seed.customer-password}") String customerPassword) {
		return args -> {
			if (!users.existsByUsername("admin")) {
				accounts.register("admin", adminPassword, Set.of(Role.ADMIN, Role.CUSTOMER));
			}
			if (!users.existsByUsername("alice")) {
				accounts.register("alice", customerPassword, Set.of(Role.CUSTOMER));
			}
		};
	}

}
