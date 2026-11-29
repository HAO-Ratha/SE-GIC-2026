package edu.itc.shop.service;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import edu.itc.shop.domain.Order;
import edu.itc.shop.repository.OrderRepository;

@Service
public class OrderService {
    private final OrderRepository orders;

    public OrderService(OrderRepository orders) {
        this.orders = orders;
    }

    @PreAuthorize("#customer == authentication.name")
    @Transactional
    public Order place(String customer, Long productId, int quantity) {
        return orders.save(new Order(customer, productId, quantity));
    }

    @PreAuthorize("hasRole('ADMIN') or #customer == authentication.name")
    public List<Order> list(String customer) {
        return orders.findByCustomer(customer);
    }

    @PreAuthorize("hasRole('ADMIN')")
    public void ship(Long id) {
        // We will fill this in later
    }

    @PreAuthorize("hasRole('ADMIN')")
    public void all() {
        // We will fill this in later
    }
}
