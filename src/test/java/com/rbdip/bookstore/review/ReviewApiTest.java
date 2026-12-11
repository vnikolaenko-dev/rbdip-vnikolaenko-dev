package com.rbdip.bookstore.review;

import static org.assertj.core.api.Assertions.assertThat;

import com.rbdip.bookstore.order.CreateOrderRequest;
import com.rbdip.bookstore.purchase.PurchaseHistory;
import com.rbdip.bookstore.reference.AbstractIntegrationTest;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;

class ReviewApiTest extends AbstractIntegrationTest {

    @Autowired
    private PurchaseHistory purchaseHistory;

    // Товар существует, покупок ещё нет. Отправляем отзыв без имени автора.
    // Ожидаем успешное создание и получение отзыва с автором anonymous.
    // Отсутствие покупки не должно запрещать отзыв: так работал исходный API.
    @Test
    void createsReviewWithoutPurchases() {
        Long productId = createProduct();
        assertThat(purchaseHistory.hasPurchases()).isFalse();
        assertReviewCanBeCreatedAndListed(productId);
    }

    // Создаём товар и заказ на него, затем отправляем отзыв без имени автора.
    // Ожидаем, что история покупок подтвердит наличие заказа,
    // а отзыв успешно сохранится и вернётся в списке с автором anonymous.
    @Test
    void createsReviewAfterPurchase() {
        Long productId = createProduct();
        assertThat(purchaseHistory.hasPurchases()).isFalse();

        var order = new CreateOrderRequest("Review Customer", "Moscow", null, "regular", null,
                List.of(new CreateOrderRequest.Item(productId, 1)));
        assertThat(restTemplate.postForEntity("/orders", order, Void.class).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);
        assertThat(purchaseHistory.hasPurchases()).isTrue();
        assertReviewCanBeCreatedAndListed(productId);
    }

    private Long createProduct() {
        var product = restTemplate.postForEntity("/products", Map.of("name", "Book", "price", "10.00"),
                ProductResponse.class);
        assertThat(product.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Long productId = Objects.requireNonNull(product.getBody(), "Missing product response body").id();
        assertThat(productId).isNotNull();
        return productId;
    }

    private void assertReviewCanBeCreatedAndListed(Long productId) {
        String endpoint = "/products/" + productId + "/reviews";
        var created = restTemplate.postForEntity(endpoint, Map.of("rating", 5, "comment", "Good book"),
                CreatedReview.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(Objects.requireNonNull(created.getBody(), "Missing review response body").id()).isNotNull();
        var listing = restTemplate.getForEntity(endpoint, ReviewResponse[].class);
        assertThat(listing.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(listing.getBody()).containsExactly(new ReviewResponse("anonymous", 5, "Good book"));
    }

    private record ProductResponse(Long id, String name) {
    }

    private record CreatedReview(Long id) {
    }

    private record ReviewResponse(String authorName, Integer rating, String comment) {
    }
}
