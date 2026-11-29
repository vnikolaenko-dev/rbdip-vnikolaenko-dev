package com.rbdip.bookstore.order;

import com.rbdip.bookstore.product.Product;
import com.rbdip.bookstore.product.ProductRepository;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ProductCatalogService {

    private final ProductRepository productRepository;

    public ProductCatalogService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    public List<ResolvedItem> resolveItems(List<CreateOrderRequest.Item> requestedItems) {
        List<ResolvedItem> resolved = new ArrayList<>(requestedItems.size());

        for (CreateOrderRequest.Item raw : requestedItems) {
            Product product = productRepository.findById(raw.productId())
                    .orElseThrow(() -> new IllegalArgumentException(
                            "product " + raw.productId() + " not found"));

            int quantity = raw.quantity() == null ? 1 : raw.quantity();
            if (quantity <= 0) {
                throw new IllegalArgumentException("quantity must be positive");
            }

            resolved.add(new ResolvedItem(product, quantity));
        }

        return resolved;
    }

    public record ResolvedItem(Product product, int quantity) {
    }
}
