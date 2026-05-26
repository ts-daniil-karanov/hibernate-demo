package com.example.hibernatedemo;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Scenario 4 — the N+1 problem, measured via Hibernate Statistics.
 *
 * <p>{@code LibraryService.countAllReviewsNaive()} loads all books, then accesses the lazy
 * {@code reviews} collection for each one inside the {@code @Transactional} session. This
 * triggers one extra SELECT per book — 1 + N statements total.
 *
 * <p>{@code LibraryService.countAllReviewsJoinFetch()} uses {@code LEFT JOIN FETCH} to pull
 * everything in a single query, but requires an explicit {@code DISTINCT} to avoid duplicate
 * book rows.
 *
 * <p>Compare to the jOOQ test where {@code MULTISET} returns nested collections in a single
 * statement with no post-processing.
 */
class Example04_NPlusOneTest extends AbstractIntegrationTest {

    @Test
    @DisplayName("Naive lazy access issues 1 + N SQL statements")
    void demonstrateNPlusOne() {
        stats.clear();

        long totalReviews = libraryService.countAllReviewsNaive();

        assertThat(totalReviews).isGreaterThan(0);
        long queryCount = stats.getPrepareStatementCount();
        assertThat(queryCount)
                .as("1 query for books + 1 per book (8 books) for lazy reviews")
                .isGreaterThanOrEqualTo(1 + 8);
    }

    @Test
    @DisplayName("JOIN FETCH resolves N+1 at the cost of needing DISTINCT")
    void joinFetchFix() {
        stats.clear();

        long totalReviews = libraryService.countAllReviewsJoinFetch();

        assertThat(totalReviews).isGreaterThan(0);
        long queryCount = stats.getPrepareStatementCount();
        assertThat(queryCount)
                .as("Single JOIN FETCH query issues exactly 1 statement")
                .isEqualTo(1L);
    }
}
