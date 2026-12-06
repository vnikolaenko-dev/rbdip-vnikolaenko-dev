package com.rbdip.bookstore.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.rbdip.bookstore.reference.AbstractIntegrationTest;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;

class NormalizedOrderApiTest extends AbstractIntegrationTest {

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private OrderItemRepository orderItemRepository;

    @BeforeEach
    void cleanCustomers() {
        jdbcTemplate.execute("TRUNCATE TABLE customers RESTART IDENTITY CASCADE");
    }

    @Test
    void reusesCustomerWithMissingPhoneAndPersistsProductReferences() {
        Long productId = createProduct();
        CreateOrderRequest request = request(productId, "Moscow", null);
        var first = restTemplate.postForEntity("/orders", request, Map.class);
        var second = restTemplate.postForEntity("/orders", request, Map.class);

        assertThat(first.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(second.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM customers", Integer.class)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForList("SELECT product_id FROM order_items ORDER BY id", Long.class))
                .containsExactly(productId, productId);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(DISTINCT customer_id) FROM orders", Integer.class))
                .isEqualTo(1);
        var orders = orderRepository.findAll();
        assertThat(orders).hasSize(2);
        assertThat(orders).allSatisfy(order -> {
            assertThat(order.getCustomerFullName()).isEqualTo("Ivan Petrov");
            assertThat(order.getCustomerAddress()).isEqualTo("Moscow");
            assertThat(order.getCustomerPhone()).isNull();
            assertThat(order.getCreatedAt()).isNotNull();
        });
        assertThat(orderItemRepository.findAll()).allSatisfy(item -> {
            assertThat(item.getId()).isNotNull();
            assertThat(item.getOrderId()).isIn(orders.stream().map(Order::getId).toList());
            assertThat(item.getProductName()).isEqualTo("Book");
            assertThat(item.getProductPrice()).isEqualByComparingTo("35.00");
            assertThat(item.getQuantity()).isEqualTo(2);
        });
        var listing = restTemplate.getForEntity("/orders", List.class);
        assertThat(listing.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(listing.getBody()).hasSize(2);
    }

    @Test
    void keepsCustomersWithDifferentContactDetailsSeparate() {
        Long productId = createProduct();
        assertThat(restTemplate.postForEntity("/orders", request(productId, "Moscow", "123"), Map.class)
                .getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(restTemplate.postForEntity("/orders", request(productId, "SPb", "456"), Map.class)
                .getStatusCode()).isEqualTo(HttpStatus.CREATED);

        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM customers", Integer.class)).isEqualTo(2);
        assertThat(orderRepository.findAll()).extracting(Order::getCustomerAddress)
                .containsExactlyInAnyOrder("Moscow", "SPb");
        assertThat(orderRepository.findAll()).extracting(Order::getCustomerPhone)
                .containsExactlyInAnyOrder("123", "456");
    }

    @Test
    void doesNotPersistCustomerOrOrderForAnUnknownProduct() {
        var response = restTemplate.postForEntity("/orders", request(999999L, "Moscow", null), Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM customers", Integer.class)).isZero();
        assertThat(orderRepository.count()).isZero();
        assertThat(orderItemRepository.count()).isZero();
    }

    private Long createProduct() {
        var response = restTemplate.postForEntity(
                "/products", Map.of("name", "Book", "price", new BigDecimal("35.00")), Map.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return ((Number) response.getBody().get("id")).longValue();
    }

    private CreateOrderRequest request(Long productId, String address, String phone) {
        return new CreateOrderRequest("Ivan Petrov", address, phone, "regular", null,
                List.of(new CreateOrderRequest.Item(productId, 2)));
    }
}
