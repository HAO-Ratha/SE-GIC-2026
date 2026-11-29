package edu.itc.shop;

import java.math.BigDecimal;
import java.util.Set;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import edu.itc.shop.domain.Product;
import edu.itc.shop.domain.Role;
import edu.itc.shop.repository.ProductRepository;
import edu.itc.shop.repository.UserAccountRepository;
import edu.itc.shop.service.AccountService;

@SpringBootApplication
public class ShopSecureApplication {
    public static void main(String[] args) {
        SpringApplication.run(ShopSecureApplication.class, args);
    }

    @Bean
    CommandLineRunner seed(ProductRepository productRepo, 
                           UserAccountRepository userRepo, 
                           AccountService accountService) {
        return args -> {
            // Seed Products
            if (productRepo.count() == 0) {
                productRepo.save(new Product("USB-C cable", new BigDecimal("7.90"), 25));
                productRepo.save(new Product("Wireless Mouse", new BigDecimal("19.90"), 15));
                productRepo.save(new Product("Keyboard", new BigDecimal("49.90"), 10));
            }
            
            // Seed Users (Admin and Alice)
            if (userRepo.count() == 0) {
                accountService.register("admin", "admin-password-123", Set.of(Role.ADMIN));
                accountService.register("alice", "alice-password-123", Set.of(Role.CUSTOMER));
            }
        };
    }
}