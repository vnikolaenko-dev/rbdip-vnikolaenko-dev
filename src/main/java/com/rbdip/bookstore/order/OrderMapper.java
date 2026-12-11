package com.rbdip.bookstore.order;

import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class OrderMapper {

    public Map<String, Object> toCreatedResponse(Order order) {
        return Map.of("id", order.getId(), "status", order.getStatus());
    }

    public Map<String, Object> toResponse(Order order) {
        return Map.of(
                "id", order.getId(),
                "customerFullName", order.getCustomerFullName(),
                "status", order.getStatus(),
                "items", order.getItems().stream().map(this::toItemResponse).toList());
    }

    private Map<String, Object> toItemResponse(OrderItem item) {
        return Map.of("productName", item.getProductName(), "quantity", item.getQuantity());
    }
}
