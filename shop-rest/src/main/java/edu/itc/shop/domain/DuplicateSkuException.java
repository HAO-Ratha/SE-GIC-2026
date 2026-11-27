package edu.itc.shop.domain;

import jakarta.ws.rs.ClientErrorException;
import jakarta.ws.rs.core.Response;

/** Thrown when a SKU already exists. Answered as HTTP 409 Conflict. */
public class DuplicateSkuException extends ClientErrorException {
    public DuplicateSkuException(String sku) {
        super("Duplicate SKU: " + sku, Response.Status.CONFLICT);
    }
}