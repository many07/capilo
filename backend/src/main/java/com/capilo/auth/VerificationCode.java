package com.capilo.auth;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.LockModeType;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.Optional;

/** 6-digit code to confirm the phone, validate the email or reset the password (spec 003, data-model.md). */
@Entity
@Table(name = "verification_code")
public class VerificationCode extends PanacheEntityBase {

    public static final int MAX_FAILED_ATTEMPTS = 5;

    public enum Purpose {
        PHONE, EMAIL, PASSWORD_RESET
    }

    public enum Channel {
        WHATSAPP, SMS, EMAIL
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "user_id", nullable = false)
    public Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    public Purpose purpose;

    /** Where the code was sent. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    public Channel channel;

    /** Stored readable in every environment (spec 002 clarification, RF-18). */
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

    private static final String LATEST = "userId = ?1 and purpose = ?2 and voidedAt is null order by sentAt desc, id desc";

    /** Latest code of the user for that purpose that was not replaced by a newer one. */
    public static Optional<VerificationCode> latestNotVoided(Long userId, Purpose purpose) {
        return find(LATEST, userId, purpose).firstResultOptional();
    }

    /** Same as {@link #latestNotVoided} but locks the row, so parallel attempts are counted one by one. */
    public static Optional<VerificationCode> latestNotVoidedForUpdate(Long userId, Purpose purpose) {
        return find(LATEST, userId, purpose).withLock(LockModeType.PESSIMISTIC_WRITE).firstResultOptional();
    }
}
