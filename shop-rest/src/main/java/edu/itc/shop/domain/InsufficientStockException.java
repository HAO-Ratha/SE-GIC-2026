package edu.itc.shop.domain;

import jakarta.ws.rs.ClientErrorException;
import jakarta.ws.rs.core.Response;

/** Thrown when a stock change would make the stock negative. Answered as HTTP 409 Conflict. */
public class InsufficientStockException extends ClientErrorException {
    public InsufficientStockException(long productId, int stock, int delta) {
        super("Product " + productId + " has stock " + stock + ", cannot change by " + delta,
                Response.Status.CONFLICT);
    }
}