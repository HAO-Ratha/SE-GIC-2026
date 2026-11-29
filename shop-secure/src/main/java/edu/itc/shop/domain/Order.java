package edu.itc.shop.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "orders")
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String customer;
    private Long productId;
    private int quantity;
    @Enumerated(EnumType.STRING)
    private Status status;

    public Order() {}
    public Order(String customer, Long productId, int quantity) {
        this.customer = customer;
        this.productId = productId;
        this.quantity = quantity;
        this.status = Status.NEW;
    }

    public Long getId() { return id; }
    public String getCustomer() { return customer; }
    public Long getProductId() { return productId; }
    public int getQuantity() { return quantity; }
    public Status getStatus() { return status; }

    public void ship() {
        status = Status.SHIPPED;
    }

    public enum Status {
        NEW, SHIPPED, CANCELLED
    }
}
