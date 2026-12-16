package com.trezora.eventbooking.identity.domain.entities;

import com.trezora.eventbooking.identity.domain.enums.AuthProvider;
import com.trezora.eventbooking.identity.domain.enums.Role;
import com.trezora.eventbooking.identity.domain.enums.UserStatus;
import com.trezora.eventbooking.identity.shared.exceptions.UserMustHaveRoleException;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User {

    @Id
    private UUID id;

    @Column(nullable = false, length = 320)
    private String email;

    @Column(name = "password_hash")
    private String passwordHash;

    @Column(name = "display_name", nullable = false, length = 100)
    private String displayName;

    @Enumerated(EnumType.STRING)
    @Column(name = "auth_provider", nullable = false, length = 20)
    private AuthProvider authProvider;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserStatus status;

    @Column(name = "email_verified_at")
    private Instant emailVerifiedAt;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    @Column(name = "failed_login_count", nullable = false)
    private int failedLoginCount;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    @Version
    private Long version;

    @CreationTimestamp
    @Column(name = "created_at",  nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Getter(AccessLevel.NONE)
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_roles", joinColumns = @JoinColumn(name = "user_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    private Set<Role> roles = new HashSet<>();

    public static User create(String email,
                              String passwordHash,
                              String displayName) {
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new IllegalArgumentException("passwordHash is required for local users");
        }

        User user = new User();
        user.id = UUID.randomUUID();
        user.email = normalizeEmail(email);
        user.passwordHash = passwordHash;
        user.displayName = requireText(displayName, "displayName").trim();
        user.authProvider = AuthProvider.LOCAL;
        user.status = UserStatus.ACTIVE;
        user.failedLoginCount = 0;
        user.roles.add(Role.ATTENDEE);
        return user;
    }

    // ---------- login behaviour ----------

    public boolean isLocked(Instant now) {
        return status == UserStatus.LOCKED || (lockedUntil != null && lockedUntil.isAfter(now));
    }

    public boolean canLogIn(Instant now) {
        return status == UserStatus.ACTIVE && !isLocked(now);
    }

    public void recordSuccessfulLogin(Instant now) {
        this.lastLoginAt = now;
        this.failedLoginCount = 0;
        this.lockedUntil = null;
    }

    public void recordFailedLogin(Instant now, int maxAttempts, Duration lockDuration) {
        this.failedLoginCount++;
        if (failedLoginCount >= maxAttempts) {
            this.lockedUntil = now.plus(lockDuration);
            this.failedLoginCount = 0;
        }
    }

    // ---------- account behaviour ----------

    public void verifyEmail(Instant now) {
        if (emailVerifiedAt == null) {
            this.emailVerifiedAt = now;
        }
    }

    public void changePassword(String newPasswordHash) {
        this.passwordHash = requireText(newPasswordHash, "newPasswordHash");
    }

    public void grantRole(Role role) {
        roles.add(Objects.requireNonNull(role));
    }

    public void revokeRole(Role role) {
        if (roles.contains(role) && roles.size() == 1) {
            throw new UserMustHaveRoleException();
        }
        roles.remove(role);
    }

    public boolean hasRole(Role role) {
        return roles.contains(role);
    }

    public void disable() {
        this.status = UserStatus.DISABLED;
    }

    public void enable() {
        this.status = UserStatus.ACTIVE;
        unlock();
    }

    public void unlock() {
        this.failedLoginCount = 0;
        this.lockedUntil = null;
    }

    public boolean isActive() { return status == UserStatus.ACTIVE; }

    public Set<Role> getRoles() {
        return Collections.unmodifiableSet(roles);
    }

    // ---------- Helpers ----------

    private static String normalizeEmail(String email) {
        return requireText(email, "email").trim().toLowerCase(Locale.ROOT);
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " cannot be blank");
        }
        return value;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof User other)) return false;
        return id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "User{id=" + id + ", email='" + email + "', status=" + status + "}";
    }
}
