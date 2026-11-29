package edu.itc.shop.service;

public class OrderNotFoundException extends RuntimeException {

	public OrderNotFoundException(long id) {
		super("Order %d was not found".formatted(id));
	}
}
