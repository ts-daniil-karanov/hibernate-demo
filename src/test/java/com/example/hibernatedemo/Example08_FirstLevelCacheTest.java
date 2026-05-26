package com.example.hibernatedemo;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Problem 4 — Stateful Session Footgun: first-level (L1) cache stale reads.
 *
 * <p>Hibernate's {@code EntityManager} keeps every loaded entity in an in-memory
 * L1 cache for the duration of the transaction. A subsequent {@code findById()} for
 * the same ID will <em>always</em> be served from this cache — it never hits the DB
 * again. This means another query in the same session (e.g., a native SQL UPDATE) that
 * changes the row is completely invisible to subsequent JPA repository calls.
 *
 * <p>The bug is silent: no exception, no warning. The code looks like a normal re-read.
 *
 * <p>Compare to {@link com.example.jooqdemo.Example08_NoCacheTest}: jOOQ has no entity
 * cache — every {@code select()} goes to the database and always returns the current value.
 */
class Example08_FirstLevelCacheTest extends AbstractIntegrationTest {

    @Test
    @DisplayName("findById() after a native SQL UPDATE returns stale L1-cached data, not DB value")
    void findByIdReturnsCachedStaleValue() {
        Long bookId = getAnyBookId();
        BigDecimal newPrice = new BigDecimal("1234.56");

        var result = libraryService.demonstrateL1CacheStaleRead(bookId, newPrice);

        // The findById() inside the same transaction returned the OLD cached price
        assertThat(result.fromL1Cache())
                .as("findById() served cached (stale) value — did not go to DB")
                .isNotEqualByComparingTo(newPrice);

        // Only after em.clear() did the re-read hit the DB and return the new price
        assertThat(result.fromDatabase())
                .as("After em.clear(), findById() went to DB and returned the updated value")
                .isEqualByComparingTo(newPrice);
    }

    @Test
    @DisplayName("The L1 cache causes fromL1Cache and fromDatabase to differ — same ID, same session")
    void l1CacheAndDatabaseDiverge() {
        Long bookId = getAnyBookId();
        BigDecimal newPrice = new BigDecimal("9999.00");

        var result = libraryService.demonstrateL1CacheStaleRead(bookId, newPrice);

        assertThat(result.fromL1Cache())
                .as("L1 cache value differs from what is actually in the DB")
                .isNotEqualByComparingTo(result.fromDatabase());
    }

    private Long getAnyBookId() {
        return libraryService.findBookByTitle("The Quiet Algorithm").getId();
    }
}
