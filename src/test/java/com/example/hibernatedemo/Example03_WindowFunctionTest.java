package com.example.hibernatedemo;

import com.example.hibernatedemo.service.LibraryService.RankedBook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Scenario 3 — window functions through the service layer.
 *
 * <p>JPQL has no window functions. {@code LibraryService.findTopNMostExpensiveBooksPerCountry()} falls
 * back to a native SQL string passed through {@code EntityManager.createNativeQuery()}.
 * Consequences:
 * <ul>
 *   <li>The query is no longer portable — it's Postgres-specific SQL.</li>
 *   <li>Result rows come back as {@code Object[]}; the mapping to a DTO is hand-written.</li>
 *   <li>Renaming a column in the migration won't cause a compile error here.</li>
 * </ul>
 *
 * <p>Compare to the jOOQ test where {@code rowNumber().over().partitionBy()} is fully
 * type-safe and does not require any string SQL.
 */
class Example03_WindowFunctionTest extends AbstractIntegrationTest {

    @Test
    @DisplayName("Top 2 most expensive books per country (native SQL because JPQL has no windows)")
    void topPricedBooksPerCountry() {
        List<RankedBook> rows = libraryService.findTopNMostExpensiveBooksPerCountry(2);

        assertThat(rows).hasSize(6);
        assertThat(rows.stream().map(RankedBook::title).toList())
                .contains("Streams in Production", "Distributed by Default",
                          "Le Cache Intransigent", "Kaizen for Code",
                          "Quiet Refactors", "Tundra Engineering");
    }
}
