package edu.itc.shop.service;

import java.util.List;

import org.springframework.security.access.prepost.PostAuthorize;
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

    @PreAuthorize("#customerId == authentication.name")
    @Transactional
    public Order place(String customerId, PlaceOrder command) {
        return orders.save(new Order(customerId, command.productId(), command.quantity()));
    }

    @PreAuthorize("hasRole('ADMIN') or #customerId == authentication.name")
    public List<Order> history(String customerId) {
        return orders.findByCustomer(customerId);
    }

    @PostAuthorize("hasRole('ADMIN') or returnObject.customer == authentication.name")
    public Order get(long id) {
        return findOrder(id);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public void ship(long id) {
        findOrder(id).ship();
    }

    @PreAuthorize("hasRole('ADMIN')")
    public List<Order> all() {
        return orders.findAll();
    }

    private Order findOrder(long id) {
        return orders.findById(id).orElseThrow(() -> new OrderNotFoundException(id));
    }

    public record PlaceOrder(long productId, int quantity) {
    }
}
