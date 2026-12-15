package com.trezora.eventbooking.identity.domain.entities;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.springframework.data.domain.Persistable;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "refresh_tokens")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RefreshToken implements Persistable<UUID> {

    private static final int USER_AGENT_MAX = 255;
    private static final int IP_ADDRESS_MAX = 45;

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "token_hash", nullable = false,  length = 64)
    private String tokenHash;

    @Column(name = "family_id",  nullable = false)
    private UUID familyId;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "replaced_by_id")
    private UUID replacedById;

    @Column(name = "user_agent", length = USER_AGENT_MAX)
    private String userAgent;

    @Column(name = "ip_address", length = IP_ADDRESS_MAX)
    private String ipAddress;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Transient
    @Getter(AccessLevel.NONE)
    private boolean newEntity;

    public static RefreshToken issue(UUID userId,
                                     String tokenHash,
                                     UUID familyId,
                                     Instant expiresAt,
                                     String userAgent,
                                     String ipAddress) {
        RefreshToken token = new RefreshToken();
        token.id = UUID.randomUUID();
        token.userId = Objects.requireNonNull(userId, "userId");
        token.tokenHash = requireText(tokenHash, "tokenHash");
        token.familyId = Objects.requireNonNull(familyId, "familyId");
        token.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt");
        token.userAgent = truncate(userAgent, USER_AGENT_MAX);
        token.ipAddress = truncate(ipAddress, IP_ADDRESS_MAX);
        token.newEntity = true;
        return token;
    }

    @Override
    public boolean isNew() {
        return newEntity;
    }

    // ---------- state ----------

    public boolean isExpired(Instant now) {
        return !expiresAt.isAfter(now);
    }

    public boolean isRevoked() {
        return revokedAt != null;
    }

    public boolean isActive(Instant now) {
        return !isRevoked() && !isExpired(now);
    }

    // ---------- behaviour ----------

    public void revoke(Instant now) {
        if (revokedAt == null) {
            this.revokedAt = Objects.requireNonNull(now, "now");
        }
    }

    public void markReplacedBy(UUID newTokenId, Instant now) {
        this.replacedById = Objects.requireNonNull(newTokenId, "newTokenId");
        revoke(now);
    }

    @PostLoad
    @PostPersist
    void markNotNew() {
        this.newEntity = false;
    }

    // ---------- helpers ----------

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value;
    }

    private static String truncate(String value, int max) {
        if (value == null) return null;
        return value.length() <= max ? value : value.substring(0, max);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof RefreshToken other)) return false;
        return id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "RefreshToken{id=" + id + ", userId=" + userId + ", familyId=" + familyId
                + ", expiresAt=" + expiresAt + ", revokedAt=" + revokedAt + "}";
    }
}
