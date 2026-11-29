package com.rbdip.bookstore.order;

import com.rbdip.bookstore.product.Product;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class OrderPersister {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;

    public OrderPersister(OrderRepository orderRepository,
                          OrderItemRepository orderItemRepository) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
    }

    @Transactional
    public Order persist(CreateOrderRequest request, List<ProductCatalogService.ResolvedItem> items) {
        Order order = new Order(
                request.customerFullName(),
                request.customerAddress(),
                request.customerPhone(),
                "new");
        order = orderRepository.save(order);

        for (ProductCatalogService.ResolvedItem item : items) {
            Product product = item.product();
            orderItemRepository.save(new OrderItem(
                    order.getId(),
                    product.getName(),
                    product.getPrice(),
                    item.quantity()));
        }

        return order;
    }
}
