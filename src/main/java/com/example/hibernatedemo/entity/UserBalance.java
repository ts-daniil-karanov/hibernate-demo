package com.example.hibernatedemo.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * Mirrors the {@code UserBalance} entity from {@code point-interest-api-internal}.
 *
 * <p>Key difference from {@link Author}: the primary key {@code userId} is assigned
 * <b>by the caller</b> — there is no {@code @GeneratedValue}. This is the exact setup
 * that triggers {@code UnexpectedRollbackException} under concurrent first-time inserts:
 *
 * <ol>
 *   <li>Thread 1 and Thread 2 both see "no row for userId=X" and try to INSERT.</li>
 *   <li>Thread 2 loses the race — its INSERT hits a primary-key violation.</li>
 *   <li>Hibernate marks Thread 2's Session as {@code rollback-only}.</li>
 *   <li>Thread 2's {@code catch} block calls {@code findById(userId)} to recover —
 *       but Spring throws {@code UnexpectedRollbackException} because the Session is
 *       already marked for rollback.</li>
 * </ol>
 *
 * <p>Compare to {@link Author} (which uses {@code @GeneratedValue}): there the symptom
 * is {@code AssertionFailure: null id in Author entry}, because after the failed INSERT
 * the in-memory entity still has {@code id = null}.
 * Both errors are symptoms of the same poisoned-Session root cause.
 */
@Entity
@Table(name = "user_balance")
public class UserBalance {

    @Id
    @Column(name = "user_id")
    private Long userId; // manually assigned — no @GeneratedValue, exactly like easyId

    @Column(name = "points", nullable = false)
    private Long points;

    /**
     * Optimistic-lock version counter — {@code Integer} (not {@code int}).
     *
     * <p>Spring Data JPA's {@code isNew()} returns {@code true} when version is {@code null},
     * so {@code save()} calls {@code EntityManager.persist()} (pure INSERT) instead of
     * {@code merge()} (SELECT + UPDATE). This makes the concurrent-insert collision
     * surface as a proper primary-key duplicate error 1062, which Spring translates to
     * {@code DataIntegrityViolationException} — the one caught in {@code findOrCreateUserBalance}.
     *
     * <p>This is the same {@code Integer version} field added to {@code UserBalance} in
     * {@code point-interest-api-internal} as part of the final fix.
     */
    @Version
    @Column(name = "version", nullable = false)
    private Integer version;

    public UserBalance() {}

    public UserBalance(Long userId, Long points) {
        this.userId = userId;
        this.points = points;
    }

    public Long getUserId() { return userId; }
    public Long getPoints() { return points; }
    public Integer getVersion() { return version; }
}
