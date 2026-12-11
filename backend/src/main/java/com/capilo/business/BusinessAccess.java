package com.capilo.business;

import com.capilo.common.PlatformClock;
import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Objects;

/** A manager's current permission over a business. Revoking deletes the row. */
@Entity
@Table(name = "business_access")
@IdClass(BusinessAccess.Key.class)
public class BusinessAccess extends PanacheEntityBase {

    @Id
    @Column(name = "business_id")
    public Long businessId;

    @Id
    @Column(name = "user_id")
    public Long userId;

    @Column(name = "granted_at", nullable = false)
    public LocalDateTime grantedAt;

    @PrePersist
    void onCreate() {
        grantedAt = PlatformClock.now();
    }

    public static boolean exists(Long businessId, Long userId) {
        return count("businessId = ?1 and userId = ?2", businessId, userId) > 0;
    }

    public static class Key implements Serializable {
        public Long businessId;
        public Long userId;

        public Key() {
        }

        public Key(Long businessId, Long userId) {
            this.businessId = businessId;
            this.userId = userId;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Key k && Objects.equals(businessId, k.businessId) && Objects.equals(userId, k.userId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(businessId, userId);
        }
    }
}
