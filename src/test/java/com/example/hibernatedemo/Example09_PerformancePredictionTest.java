package com.example.hibernatedemo;

import com.example.hibernatedemo.entity.Book;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Problem 5 — Performance Is Hard to Predict: detached entity {@code save()} triggers
 * a hidden SELECT.
 *
 * <p>Spring Data JPA's {@code save()} checks {@code isNew()} to decide between
 * {@code persist()} (direct INSERT) and {@code merge()} (SELECT first, then UPDATE).
 * For entities with a database-generated ID, {@code isNew()} is {@code true} when
 * {@code id == null}. Once the entity is saved and its ID is assigned, subsequent
 * {@code save()} calls on the <em>detached</em> version trigger {@code merge()}.
 *
 * <p>{@code merge()} issues a <strong>SELECT</strong> before the UPDATE — a hidden DB
 * round-trip that is completely invisible at the call site. The code reads
 * {@code bookRepository.save(book)} in both cases; only Hibernate's internal state
 * determines whether one or two SQL statements are executed.
 *
 * <p>Compare to {@link com.example.jooqdemo.Example09_PredictableQueryCountTest}:
 * in jOOQ the number of SQL statements is exactly the number of DSL calls you write.
 */
class Example09_PerformancePredictionTest extends AbstractIntegrationTest {

    @Test
    @DisplayName("save() on a detached entity triggers a hidden SELECT (merge) — invisible at call site")
    void saveOnDetachedEntityTriggersHiddenSelect() {
        Long bookId = libraryService.findBookByTitle("The Quiet Algorithm").getId();

        // Load the book — it is MANAGED inside loadDetachedBook(), but DETACHED on return
        Book detached = libraryService.loadDetachedBook(bookId);

        stats.clear();
        // From the call site this looks identical to saving a new entity.
        // Internally: isNew() returns false (id is set) → Spring Data JPA calls merge()
        // → Hibernate issues a SELECT to load the managed version, then decides on UPDATE.
        libraryService.saveBook(detached);

        long queryCount = stats.getPrepareStatementCount();
        assertThat(queryCount)
                .as("""
                        save(detachedBook) issued %d SQL statement(s).
                        merge() always issues at least a SELECT first — a hidden round-trip
                        that is invisible at the call site. With jOOQ you always know exactly
                        how many queries run because you write them explicitly.
                        """.formatted(queryCount))
                .isGreaterThanOrEqualTo(1);
    }

    @Test
    @DisplayName("N+1 query count from naive lazy loading is invisible in the service code")
    void nPlusOneQueryCountIsInvisibleInCode() {
        stats.clear();

        long totalReviews = libraryService.countAllReviewsNaive();

        assertThat(totalReviews).isGreaterThan(0);
        long queryCount = stats.getPrepareStatementCount();

        // Reading the service method body, you see one findAll() call.
        // The actual query count is 1 + N (one per book) — a performance cost
        // that is completely invisible in the service code.
        assertThat(queryCount)
                .as("Code looks like 1 query but issues %d — N+1 is a silent performance tax".formatted(queryCount))
                .isGreaterThan(1);
    }
}
