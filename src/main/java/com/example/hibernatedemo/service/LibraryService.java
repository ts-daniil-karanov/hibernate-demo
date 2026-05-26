package com.example.hibernatedemo.service;

import com.example.hibernatedemo.entity.Author;
import com.example.hibernatedemo.entity.Book;
import com.example.hibernatedemo.entity.UserBalance;
import com.example.hibernatedemo.repository.AuthorRepository;
import com.example.hibernatedemo.repository.BookRepository;
import com.example.hibernatedemo.repository.UserBalanceRepository;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LibraryService {

    private final AuthorRepository authorRepository;
    private final BookRepository bookRepository;
    private final UserBalanceRepository userBalanceRepository;
    private final EntityManager em;

    // ── Example 01 ────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<String> findAuthorNamesByCountry(String country) {
        return authorRepository.findByCountryOrderByName(country)
                .stream()
                .map(Author::getName)
                .toList();
    }

    // ── Example 02 ────────────────────────────────────────────────────────────

    public record BookView(String title, BigDecimal price, String authorName) {}

    @Transactional(readOnly = true)
    public List<BookView> findBooksByCountry(String country) {
        return bookRepository.findAll().stream()
                .filter(b -> country.equals(b.getAuthor().getCountry()))
                .sorted((a, b) -> b.getPrice().compareTo(a.getPrice()))
                .map(b -> new BookView(b.getTitle(), b.getPrice(), b.getAuthor().getName()))
                .toList();
    }

    // ── Example 03 ────────────────────────────────────────────────────────────

    public record RankedBook(String title, BigDecimal price, String country) {}

    /**
     * Returns the {@code topN} most expensive books for each country, ranked by price descending.
     *
     * <p>JPQL has no window function support, so this method falls back to a native SQL string
     * passed through {@code EntityManager.createNativeQuery()}. Consequences:
     * <ul>
     *   <li>The query is dialect-specific SQL — not portable across databases.</li>
     *   <li>Result rows come back as {@code Object[]}; the DTO mapping is hand-written.</li>
     *   <li>Renaming a column in a migration will not cause a compile error here.</li>
     * </ul>
     *
     * <p>Compare to jOOQ where {@code rowNumber().over().partitionBy()} is fully type-safe
     * and requires no raw SQL string.
     */
    @Transactional(readOnly = true)
    public List<RankedBook> findTopNMostExpensiveBooksPerCountry(int topN) {
        String sql = """
                SELECT title, price, country FROM (
                    SELECT b.title AS title, b.price AS price, a.country AS country,
                           ROW_NUMBER() OVER (PARTITION BY a.country ORDER BY b.price DESC) AS rn
                    FROM book b JOIN author a ON a.id = b.author_id
                ) ranked WHERE rn <= %d ORDER BY country, price DESC
                """.formatted(topN);

        @SuppressWarnings("unchecked")
        List<Object[]> raw = em.createNativeQuery(sql).getResultList();
        return raw.stream()
                .map(r -> new RankedBook((String) r[0], (BigDecimal) r[1], (String) r[2]))
                .toList();
    }

    // ── Example 04 ────────────────────────────────────────────────────────────

    /**
     * Loads all books, then accesses lazy reviews for each one.
     * Triggers 1 + N SQL statements — the canonical Hibernate N+1 problem.
     */
    @Transactional(readOnly = true)
    public long countAllReviewsNaive() {
        return bookRepository.findAllLazy().stream()
                .mapToLong(b -> b.getReviews().size())   // lazy load per book
                .sum();
    }

    /**
     * Same query using JOIN FETCH — one SQL statement, but requires DISTINCT
     * because Hibernate duplicates book rows for each review in the join result.
     */
    @Transactional(readOnly = true)
    public long countAllReviewsJoinFetch() {
        return bookRepository.findAllWithReviews().stream()
                .mapToLong(b -> b.getReviews().size())
                .sum();
    }

    // ── Example 05 ────────────────────────────────────────────────────────────

    /**
     * Returns a Book entity that is detached once this @Transactional method returns.
     * Callers that touch lazy fields after this call will get LazyInitializationException.
     */
    @Transactional(readOnly = true)
    public Book findBookByTitle(String title) {
        return bookRepository.findByTitle(title).orElseThrow();
    }

    // ── Example 06 ────────────────────────────────────────────────────────────

    /**
     * Dirty checking in action: the price field is mutated inside the transaction.
     * No explicit {@code save()} call is needed — Hibernate detects the change at flush time
     * and issues an UPDATE automatically.
     */
    @Transactional
    public void updateBookPriceWithDirtyChecking(Long bookId, BigDecimal newPrice) {
        Book book = bookRepository.findById(bookId).orElseThrow();
        book.setPrice(newPrice);
        // No save() — Hibernate's dirty checking emits UPDATE on commit.
    }

    // ── Example 08: First-level (L1) cache — stale reads ─────────────────────

    public record CacheComparison(BigDecimal fromL1Cache, BigDecimal fromDatabase) {}

    /**
     * Within a single transaction, {@code findById()} for the same ID always serves
     * from Hibernate's in-memory L1 cache — even after a native SQL statement updates
     * the underlying DB row.
     *
     * <p>Fix: call {@code em.clear()} to evict the cache before the re-read.
     */
    @Transactional
    public CacheComparison demonstrateL1CacheStaleRead(Long bookId, BigDecimal newPrice) {
        bookRepository.findById(bookId).orElseThrow();  // warms the L1 cache

        // Bypass the Hibernate session — update the row directly via JDBC
        em.createNativeQuery("UPDATE book SET price = :p WHERE id = :id")
                .setParameter("p", newPrice)
                .setParameter("id", bookId)
                .executeUpdate();

        // Re-fetch via repository: served from L1 cache → stale!
        BigDecimal fromL1Cache = bookRepository.findById(bookId).orElseThrow().getPrice();

        // Evict L1 cache, force re-read from DB
        em.clear();
        BigDecimal fromDatabase = bookRepository.findById(bookId).orElseThrow().getPrice();

        return new CacheComparison(fromL1Cache, fromDatabase);
    }

    // ── Example 09: Detached entity merge — hidden SELECT ────────────────────

    /**
     * Loads a book entity and returns it. Because this method is {@code @Transactional},
     * the entity is <em>managed</em> inside the method but becomes <em>detached</em> the
     * moment the transaction closes and this method returns.
     */
    @Transactional(readOnly = true)
    public Book loadDetachedBook(Long bookId) {
        return bookRepository.findById(bookId).orElseThrow();
    }

    /**
     * Calls {@code save()} on whatever book is passed in.
     *
     * <p>If the book is <em>detached</em> (loaded in a previous transaction), Spring Data
     * JPA cannot tell whether its state matches the DB, so it calls {@code merge()} which
     * issues a <strong>SELECT</strong> before deciding whether to UPDATE. This hidden SELECT
     * is invisible at the call site — the code just says {@code save(book)}.
     *
     * <p>If the book is <em>new</em> (id == null), Spring Data JPA calls {@code persist()}
     * directly — no SELECT.
     */
    @Transactional
    public void saveBook(Book book) {
        bookRepository.save(book);
    }

    // ── Example 07 — BUGGY concurrent insert ──────────────────────────────────

    /**
     * Returns the author with the given name, creating it if it does not yet exist.
     *
     * <p><b>This implementation is BROKEN under concurrent load.</b>
     *
     * <p>When two threads both see "no author found" and race to INSERT:
     * <ol>
     *   <li>The losing thread's {@code saveAndFlush} throws
     *       {@link DataIntegrityViolationException} (duplicate name).</li>
     *   <li>Hibernate marks the Session as {@code rollback-only}.</li>
     *   <li>The {@code catch} block calls {@code findByName} to recover — but Hibernate
     *       refuses to execute any SQL on a rollback-only session, throwing
     *       {@code UnexpectedRollbackException: Transaction silently rolled back because
     *       it has been marked as rollback-only}.</li>
     * </ol>
     *
     * <p>Fix: run the INSERT in a {@code REQUIRES_NEW} nested transaction (separate bean)
     * so that only the inner transaction is poisoned on failure.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Author findOrCreate(String name, String country) {
        return authorRepository.findByName(name).orElseGet(() -> {
            try {
                return authorRepository.saveAndFlush(new Author(name, country));
            } catch (DataIntegrityViolationException e) {
                // Intent: another thread won the INSERT race — re-read the row it created.
                // BUG: Hibernate's Session is already rollback-only; this throws.
                return authorRepository.findByName(name).orElseThrow();
            }
        });
    }

    // ── Example 07 (exact replica of point-interest-api-internal) ─────────────

    /**
     * Returns the user balance for the given userId, creating it if it does not exist.
     *
     * <p>This is a 1:1 replica of
     * {@code com.rakuten.point.interest.service.UserService#ensureUserBalanceAndSignLatestAgreement}
     * from {@code point-interest-api-internal}.
     *
     * <p><b>This implementation is BROKEN under concurrent load.</b> It produces
     * {@code UnexpectedRollbackException} — identical to the bug reported by QA.
     *
     * <p>Why {@code UnexpectedRollbackException} here (not {@code AssertionFailure}
     * as in {@link #findOrCreate})?
     * <ul>
     *   <li>{@code userId} is a <b>manually assigned</b> {@code @Id} — there is no
     *       {@code @GeneratedValue}. After the failed INSERT the in-memory entity still
     *       has a non-null id, so Hibernate does not hit the "null id" check.</li>
     *   <li>Instead, Hibernate simply marks the Session as {@code rollback-only}.</li>
     *   <li>When {@code findById(userId)} is called in the {@code catch} block,
     *       Spring's transaction interceptor sees a rollback-only session and throws
     *       {@code UnexpectedRollbackException: Transaction silently rolled back because
     *       it has been marked as rollback-only}.</li>
     * </ul>
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public UserBalance findOrCreateUserBalance(long userId) {
        return userBalanceRepository.findById(userId).orElseGet(() -> {
            try {
                return userBalanceRepository.saveAndFlush(new UserBalance(userId, 0L));
            } catch (Exception e) {
                // Intent: another thread already created this row — re-read it.
                // BUG: Hibernate's Session is marked as rollback-only after the failed INSERT.
                // This throws UnexpectedRollbackException — exactly the QA-reported error.
                return userBalanceRepository.findById(userId).orElseThrow();
            }
        });
    }
}
