package com.trezora.eventbooking.identity.application.commands;

import com.trezora.eventbooking.identity.domain.enums.Role;

import java.util.UUID;

public record GrantRoleCommand(UUID targetUserId, Role role, UUID actorId) {}
