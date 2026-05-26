package com.example.hibernatedemo;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Scenario 1 — simple read via the service layer.
 *
 * <p>The query itself lives in {@code LibraryService.findAuthorNamesByCountry()}, which
 * delegates to a Spring Data JPA repository method. The filter is a JPQL string —
 * a typo in the column name only surfaces at runtime. Compare to the matching jOOQ test
 * where the same filter is a compiler-checked {@code TableField<AuthorRecord, String>}.
 */
class Example01_SimpleReadTest extends AbstractIntegrationTest {

    @Test
    @DisplayName("Fetch author names from a given country, ordered by name")
    void fetchAuthorsFromUs() {
        List<String> names = libraryService.findAuthorNamesByCountry("US");

        assertThat(names).containsExactly("Jane Smith", "John Williams");
    }
}
