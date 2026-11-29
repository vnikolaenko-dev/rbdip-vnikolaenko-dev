package com.rbdip.bookstore.order;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

    private final CreateOrderRequestValidator validator;
    private final ProductCatalogService productCatalogService;
    private final PricingCalculator pricingCalculator;
    private final OrderPersister orderPersister;
    private final OrderNotificationSender notificationSender;

    public OrderService(CreateOrderRequestValidator validator,
                        ProductCatalogService productCatalogService,
                        PricingCalculator pricingCalculator,
                        OrderPersister orderPersister,
                        OrderNotificationSender notificationSender) {
        this.validator = validator;
        this.productCatalogService = productCatalogService;
        this.pricingCalculator = pricingCalculator;
        this.orderPersister = orderPersister;
        this.notificationSender = notificationSender;
    }

    @Transactional
    public Order createOrder(CreateOrderRequest request) {
        validator.validate(request);

        List<ProductCatalogService.ResolvedItem> items =
                productCatalogService.resolveItems(request.items());

        BigDecimal total = pricingCalculator.calculateOrderTotal(
                toLineItems(items),
                resolveCustomerType(request.customerType()),
                request.couponCode());

        Order order = orderPersister.persist(request, items);
        notificationSender.sendOrderConfirmation(
                request.customerFullName(), order.getId(), total);

        return order;
    }

    private List<PricingCalculator.LineItem> toLineItems(
            List<ProductCatalogService.ResolvedItem> items) {
        return items.stream()
                .map(item -> new PricingCalculator.LineItem(
                        item.product().getPrice(), item.quantity()))
                .toList();
    }

    private String resolveCustomerType(String customerType) {
        return customerType == null ? "regular" : customerType;
    }
}
