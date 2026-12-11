package com.rbdip.bookstore.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.rbdip.bookstore.purchase.PurchaseHistory;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ReviewServiceTest {

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void consultsPurchaseHistoryWithoutRestrictingReviewCreation(boolean hasPurchases) {
        ReviewRepository repository = mock(ReviewRepository.class);
        PurchaseHistory history = mock(PurchaseHistory.class);
        when(history.hasPurchases()).thenReturn(hasPurchases);
        when(repository.save(any(Review.class))).thenAnswer(invocation -> invocation.getArgument(0));
        ReviewService service = new ReviewService(repository, history);

        Review review = service.addReview(1L, null, 5, "Good book");

        verify(history).hasPurchases();
        verify(repository).save(review);
        assertThat(review.getAuthorName()).isEqualTo("anonymous");
        assertThat(review.getProductId()).isEqualTo(1L);
    }
}
