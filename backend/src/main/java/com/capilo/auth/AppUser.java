package com.capilo.auth;

import com.capilo.common.PlatformClock;
import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import io.quarkus.security.jpa.Password;
import io.quarkus.security.jpa.PasswordType;
import io.quarkus.security.jpa.Roles;
import io.quarkus.security.jpa.UserDefinition;
import io.quarkus.security.jpa.Username;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Optional;

/** Platform administrator or business manager. End clients have no account. */
@Entity
@Table(name = "app_user")
@UserDefinition
public class AppUser extends PanacheEntityBase {

    public static final String ROLE_ADMIN = "ADMIN";
    public static final String ROLE_MANAGER = "MANAGER";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    /** Stored lowercase; unique. */
    @Username
    @Column(nullable = false, unique = true, length = 254)
    public String email;

    /** Bcrypt hash in modular crypt format; never exposed. */
    @Password(PasswordType.MCF)
    @Column(name = "password_hash", nullable = false, length = 100)
    public String passwordHash;

    @Roles
    @Column(nullable = false, length = 10)
    public String role;

    @Column(nullable = false)
    public boolean blocked;

    /** False until the registration code is confirmed; unverified accounts cannot log in (spec 002). */
    @Column(name = "email_verified", nullable = false)
    public boolean emailVerified = true;

    @Column(name = "created_at", nullable = false)
    public LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        createdAt = PlatformClock.now();
    }

    public static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    public static Optional<AppUser> findByEmail(String email) {
        return find("email", normalizeEmail(email)).firstResultOptional();
    }

    public boolean isManager() {
        return ROLE_MANAGER.equals(role);
    }
}
