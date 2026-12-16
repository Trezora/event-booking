package com.trezora.eventbooking.identity.application.queries;

import com.trezora.eventbooking.identity.domain.enums.Role;
import com.trezora.eventbooking.identity.domain.enums.UserStatus;

import org.springframework.data.domain.Pageable;

public record GetUsersQuery(String email, UserStatus status, Role role, Pageable pageable) {}