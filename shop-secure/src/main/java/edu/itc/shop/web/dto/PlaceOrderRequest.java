package edu.itc.shop.web.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record PlaceOrderRequest(@NotNull @Positive Long productId, @NotNull @Positive Integer quantity) {
}
