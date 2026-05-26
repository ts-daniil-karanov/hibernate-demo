package com.example.hibernatedemo;

import com.example.hibernatedemo.entity.Book;
import org.hibernate.LazyInitializationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Scenario 5 — the LazyInitializationException footgun.
 *
 * <p>{@code LibraryService.findBookByTitle()} is {@code @Transactional(readOnly = true)}.
 * It returns a {@link Book} entity. The moment the service method returns, Spring commits
 * the read-only transaction and closes the Hibernate Session. The entity is now
 * <em>detached</em>.
 *
 * <p>Any attempt to touch a lazy-loaded collection ({@code book.getReviews()}) outside
 * that session throws {@link LazyInitializationException} — a class of bug that does not
 * exist in jOOQ, where query results are always plain, fully-materialized Java objects.
 */
class Example05_LazyInitializationExceptionTest extends AbstractIntegrationTest {

    @Test
    @DisplayName("Accessing lazy field after the session closes throws LazyInitializationException")
    void lazyInitializationExceptionAfterSessionCloses() {
        // @Transactional session opens, book is loaded, session closes on return.
        Book detached = libraryService.findBookByTitle("The Quiet Algorithm");

        // The session is gone. The proxy for reviews cannot initialize.
        assertThatThrownBy(() -> {
            int ignored = detached.getReviews().size();
        }).isInstanceOf(LazyInitializationException.class);
    }

    @Test
    @DisplayName("The entity's eager fields are accessible even after the session closes")
    void eagerFieldsWorkAfterSessionCloses() {
        Book detached = libraryService.findBookByTitle("The Quiet Algorithm");

        // These columns were loaded eagerly in the same SELECT — no proxy, no exception.
        assertThat(detached.getTitle()).isEqualTo("The Quiet Algorithm");
        assertThat(detached.getPrice()).isPositive();
    }
}
