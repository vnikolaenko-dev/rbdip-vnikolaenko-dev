package com.rbdip.bookstore.order;

import org.springframework.stereotype.Component;

@Component
public class CreateOrderRequestValidator {

    public void validate(CreateOrderRequest request) {
        requireNonBlank(request.customerFullName(), "customerFullName is required");
        requireNonBlank(request.customerAddress(), "customerAddress is required");

        if (request.items() == null || request.items().isEmpty()) {
            throw new IllegalArgumentException("order must contain at least one item");
        }

        for (CreateOrderRequest.Item item : request.items()) {
            if (item.productId() == null) {
                throw new IllegalArgumentException("productId is required");
            }
        }
    }

    private void requireNonBlank(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
    }
}
