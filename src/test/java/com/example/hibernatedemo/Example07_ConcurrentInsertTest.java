package com.example.hibernatedemo;

import com.example.hibernatedemo.entity.UserBalance;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.UnexpectedRollbackException;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Scenario 7 — concurrent first-insert with catch-and-retry (exact replica of
 * {@code point-interest-api-internal}).
 *
 * <p>{@code LibraryService.findOrCreateUserBalance(userId)} mirrors
 * {@code UserService#ensureUserBalanceAndSignLatestAgreement} from the real API.
 * {@code UserBalance.userId} is a manually-assigned {@code @Id} with no
 * {@code @GeneratedValue} — identical to {@code UserBalance.easyId} in production.
 *
 * <p><b>This test is expected to FAIL.</b>
 *
 * <p>When multiple threads call {@code findOrCreateUserBalance(SAME_USER_ID)}:
 * <ol>
 *   <li>All threads see "no row" and race to INSERT.</li>
 *   <li>One thread wins; the others hit a primary-key violation and catch
 *       {@code DataIntegrityViolationException}.</li>
 *   <li>Hibernate marks the Session as {@code rollback-only}.</li>
 *   <li>The {@code findById} re-read in the {@code catch} block triggers
 *       {@code UnexpectedRollbackException: Transaction silently rolled back because
 *       it has been marked as rollback-only} — the exact error reported by QA.</li>
 * </ol>
 *
 * <p>Why {@code UnexpectedRollbackException} and not {@code AssertionFailure}?
 * Because {@code userId} is already set in memory before the INSERT — there is no
 * {@code null} id to trip over. Hibernate simply marks the session rollback-only, and
 * Spring throws when the next statement tries to use it.
 *
 * <p>Fix (applied in production): wrap the INSERT in a {@code REQUIRES_NEW} separate
 * bean ({@code UserBalanceInserter}) so only the inner transaction is poisoned.
 *
 * <p>Compare to {@code Example06_ConcurrentInsertTest} in {@code jooq-demo}: no session,
 * no poisoning — a plain {@code try/catch} with {@code READ_COMMITTED} is enough.
 */
class Example07_ConcurrentInsertTest extends AbstractIntegrationTest {

    private static final int  THREADS        = 10;
    private static final long SHARED_USER_ID = 99999L;

    @Test
    @DisplayName("Hibernate + manual @Id: catch-and-retry is BROKEN — throws UnexpectedRollbackException (same as QA-reported bug)")
    void allThreadsShouldReturnUserBalanceButSomeFail() throws Exception {
        CountDownLatch ready = new CountDownLatch(THREADS);
        CountDownLatch go    = new CountDownLatch(1);

        ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor();
        List<Future<UserBalance>> futures = new ArrayList<>();

        for (int i = 0; i < THREADS; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                go.await();
                return libraryService.findOrCreateUserBalance(SHARED_USER_ID);
            }));
        }

        ready.await();
        go.countDown();
        pool.shutdown();

        List<UserBalance> successes = new ArrayList<>();
        List<Throwable>   failures  = new ArrayList<>();

        for (Future<UserBalance> f : futures) {
            try {
                successes.add(f.get());
            } catch (ExecutionException e) {
                failures.add(e.getCause());
            }
        }

        String failureDetails = failures.stream()
                .map(t -> "  " + t.getClass().getName() + ": " + t.getMessage())
                .collect(Collectors.joining("\n"));

        // ── This assertion FAILS — failures is NOT empty ──────────────────────
        assertThat(failures)
                .as("""
                        Expected all %d threads to return a UserBalance, but %d thread(s) failed.

                        This is the exact error QA reported in point-interest-api-internal:
                        UnexpectedRollbackException — "Transaction silently rolled back because
                        it has been marked as rollback-only"

                        Root cause: Hibernate marks the Session rollback-only after the failed INSERT.
                        The re-read in the catch block uses the same poisoned Session → Spring throws.

                        Exceptions thrown:
                        %s

                        Fix: wrap the INSERT in a @Transactional(REQUIRES_NEW) separate bean.
                        """.formatted(THREADS, failures.size(), failureDetails))
                .isEmpty();

        // If we got here (we won't), verify the results
        assertThat(successes).hasSize(THREADS);
        assertThat(successes).allSatisfy(ub ->
                assertThat(ub.getUserId()).isEqualTo(SHARED_USER_ID));
    }
}
