package com.trezora.eventbooking.identity.application.commands;

import java.util.UUID;

public record DisableUserCommand(UUID targetUserId, UUID actorId) {}
