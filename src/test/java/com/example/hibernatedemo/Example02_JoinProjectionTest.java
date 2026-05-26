package com.example.hibernatedemo;

import com.example.hibernatedemo.service.LibraryService.BookView;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Scenario 2 — JOIN with projection through the service layer.
 *
 * <p>{@code LibraryService.findBooksByCountry()} joins books with their authors internally.
 * Hibernate uses a fetch-all approach here and filters in memory; a JPQL constructor
 * expression would keep the SQL but require the fully-qualified class name as a string —
 * mistakes there surface only at runtime, not at compile time.
 */
class Example02_JoinProjectionTest extends AbstractIntegrationTest {

    @Test
    @DisplayName("Books with their author name for US, ordered by price descending")
    void booksWithAuthorByCountry() {
        List<BookView> rows = libraryService.findBooksByCountry("US");

        assertThat(rows).hasSize(4);
        assertThat(rows.get(0).title()).isEqualTo("Streams in Production");
        assertThat(rows.get(0).price()).isEqualByComparingTo("41.75");
        assertThat(rows.get(0).authorName()).isEqualTo("John Williams");
    }
}
