package com.trezora.eventbooking.identity.persistence;

import com.trezora.eventbooking.identity.domain.entities.User;
import com.trezora.eventbooking.identity.domain.enums.Role;
import com.trezora.eventbooking.identity.domain.enums.UserStatus;
import org.springframework.data.jpa.domain.Specification;

import java.util.Locale;

public final class UserSpecifications {

    private UserSpecifications() {}

    public static Specification<User> emailContains(String email) {
        return (root, query, cb) -> email == null || email.isBlank()
                ? null
                : cb.like(root.get("email"), "%" + email.trim().toLowerCase(Locale.ROOT) + "%");
    }

    public static Specification<User> hasStatus(UserStatus status) {
        return (root, query, cb) -> status == null ? null : cb.equal(root.get("status"), status);
    }

    public static Specification<User> hasRole(Role role) {
        return (root, query, cb) -> role == null ? null : cb.isMember(role, root.get("roles"));
    }

}
