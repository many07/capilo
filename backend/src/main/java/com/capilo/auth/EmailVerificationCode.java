package com.capilo.auth;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.LockModeType;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.Optional;

/** 6-digit code sent by email to confirm a new manager account (spec 002, data-model.md). */
@Entity
@Table(name = "email_verification_code")
public class EmailVerificationCode extends PanacheEntityBase {

    public static final int MAX_FAILED_ATTEMPTS = 5;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "user_id", nullable = false)
    public Long userId;

    /** Stored readable in every environment (clarification 2026-12-06). */
    @Column(nullable = false, length = 6)
    public String code;

    @Column(name = "sent_at", nullable = false)
    public LocalDateTime sentAt;

    @Column(name = "expires_at", nullable = false)
    public LocalDateTime expiresAt;

    @Column(name = "failed_attempts", nullable = false)
    public int failedAttempts;

    @Column(name = "used_at")
    public LocalDateTime usedAt;

    @Column(name = "voided_at")
    public LocalDateTime voidedAt;

    /** Latest code of the user that was not replaced by a newer one. */
    public static Optional<EmailVerificationCode> latestNotVoided(Long userId) {
        return find("userId = ?1 and voidedAt is null order by sentAt desc, id desc", userId)
                .firstResultOptional();
    }

    /** Same as {@link #latestNotVoided} but locks the row, so parallel attempts are counted one by one. */
    public static Optional<EmailVerificationCode> latestNotVoidedForUpdate(Long userId) {
        return find("userId = ?1 and voidedAt is null order by sentAt desc, id desc", userId)
                .withLock(LockModeType.PESSIMISTIC_WRITE)
                .firstResultOptional();
    }
}
