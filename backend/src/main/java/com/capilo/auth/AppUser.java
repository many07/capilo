package com.capilo.auth;

import com.capilo.common.DominicanPhone;
import com.capilo.common.PlatformClock;
import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Optional;

/**
 * Platform administrator or business manager. End clients have no account (spec 003, data-model.md).
 * Login is resolved by AccountIdentityProvider with the phone or the username (spec 004, research §1).
 */
@Entity
@Table(name = "app_user")
public class AppUser extends PanacheEntityBase {

    public static final String ROLE_ADMIN = "ADMIN";
    public static final String ROLE_MANAGER = "MANAGER";

    public enum DocumentType {
        CEDULA, PASSPORT
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    /** Identifies the account holder; stored trimmed, 2 to 120 characters. */
    @Column(name = "full_name", nullable = false, length = 120)
    public String fullName;

    /** Lowercase, 3 to 30 characters; unique among all accounts, active or pending (spec 004). */
    @Column(nullable = false, unique = true, length = 30)
    public String username;

    /** Dominican phone as 10 digits; unique and used to log in. */
    @Column(nullable = false, unique = true, length = 10)
    public String phone;

    /** Stored lowercase; unique among active accounts only (research §5). */
    @Column(nullable = false, length = 254)
    public String email;

    /** Null only for the administrator. */
    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", length = 10)
    public DocumentType documentType;

    @Column(name = "document_number", length = 20)
    public String documentNumber;

    /** Bcrypt hash in modular crypt format; never exposed. */
    @Column(name = "password_hash", nullable = false, length = 100)
    public String passwordHash;

    @Column(nullable = false, length = 10)
    public String role;

    @Column(nullable = false)
    public boolean blocked;

    /** False until the phone code is confirmed; only accounts with true can log in. */
    @Column(name = "phone_verified", nullable = false)
    public boolean phoneVerified;

    /** "Validado" in the profile; never blocks anything (spec 003, RF-09). */
    @Column(name = "email_verified", nullable = false)
    public boolean emailVerified;

    @Column(name = "created_at", nullable = false)
    public LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        createdAt = PlatformClock.now();
    }

    public static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    /** Finds the account by phone written in any accepted format (research §9). */
    public static Optional<AppUser> findByPhone(String phone) {
        String normalized = DominicanPhone.normalize(phone);
        return normalized == null ? Optional.empty() : find("phone", normalized).firstResultOptional();
    }

    /** Finds any account, active or pending, by username in any letter case. */
    public static Optional<AppUser> findByUsername(String username) {
        if (username == null || username.isBlank()) {
            return Optional.empty();
        }
        return find("username", username.trim().toLowerCase(Locale.ROOT)).firstResultOptional();
    }

    /**
     * Finds the account for what was typed in "Teléfono o usuario": a Dominican phone looks up by
     * phone, anything else by username. Both are unique, so there is at most one (research §3).
     */
    public static Optional<AppUser> findByLogin(String login) {
        return DominicanPhone.normalize(login) != null ? findByPhone(login) : findByUsername(login);
    }

    public boolean isManager() {
        return ROLE_MANAGER.equals(role);
    }
}
