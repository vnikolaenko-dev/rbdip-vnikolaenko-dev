package com.rbdip.bookstore.order;

import com.rbdip.bookstore.customer.Customer;
import com.rbdip.bookstore.customer.CustomerRepository;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class OrderPersister {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final CustomerRepository customerRepository;

    public OrderPersister(OrderRepository orderRepository,
                          OrderItemRepository orderItemRepository,
                          CustomerRepository customerRepository) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.customerRepository = customerRepository;
    }

    @Transactional
    public Order persist(CreateOrderRequest request, List<ProductCatalogService.ResolvedItem> items) {
        Customer customer = customerRepository.findByFullNameAndAddressAndPhone(
                request.customerFullName(), request.customerAddress(), request.customerPhone())
                .orElseGet(() -> customerRepository.save(new Customer(
                        request.customerFullName(), request.customerAddress(), request.customerPhone())));
        Order order = orderRepository.save(new Order(customer, "new"));

        for (ProductCatalogService.ResolvedItem item : items) {
            orderItemRepository.save(new OrderItem(order.getId(), item.product(), item.quantity()));
        }

        return order;
    }
}
