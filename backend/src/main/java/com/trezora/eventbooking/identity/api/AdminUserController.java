package com.trezora.eventbooking.identity.api;

import com.trezora.eventbooking.identity.application.commands.*;
import com.trezora.eventbooking.identity.application.dtos.AdminUserResponse;
import com.trezora.eventbooking.identity.application.queries.GetUserByIdQuery;
import com.trezora.eventbooking.identity.application.queries.GetUserByIdQueryHandler;
import com.trezora.eventbooking.identity.application.queries.GetUsersQuery;
import com.trezora.eventbooking.identity.application.queries.GetUsersQueryHandler;
import com.trezora.eventbooking.identity.domain.enums.Role;
import com.trezora.eventbooking.identity.domain.enums.UserStatus;
import com.trezora.eventbooking.shared.web.PageResponse;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.Objects;
import java.util.UUID;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

    private final GetUsersQueryHandler getUsersQueryHandler;
    private final GetUserByIdQueryHandler getUserByIdQueryHandler;
    private final DisableUserCommandHandler disableUserCommandHandler;
    private final EnableUserCommandHandler enableUserCommandHandler;
    private final UnlockUserCommandHandler unlockUserCommandHandler;
    private final GrantRoleCommandHandler grantRoleCommandHandler;
    private final RevokeRoleCommandHandler revokeRoleCommandHandler;

    @GetMapping
    public PageResponse<AdminUserResponse> getUsers(
            @RequestParam(required = false) String email,
            @RequestParam(required = false) UserStatus status,
            @RequestParam(required = false) Role role,
            @ParameterObject
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return getUsersQueryHandler.handle(new GetUsersQuery(email, status, role, pageable));
    }

    @GetMapping("/{id}")
    public AdminUserResponse getUser(@PathVariable UUID id) {
        return getUserByIdQueryHandler.handle(new GetUserByIdQuery(id));
    }

    @PostMapping("/{id}/disable")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disableUser(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        UUID actorId = UUID.fromString(Objects.requireNonNull(jwt.getSubject(), "JWT subject is required"));
        disableUserCommandHandler.handle(new DisableUserCommand(id, actorId));
    }

    @PostMapping("/{id}/enable")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void enableUser(@PathVariable UUID id) {
        enableUserCommandHandler.handle(new EnableUserCommand(id));
    }

    @PostMapping("/{id}/unlock")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unlockUser(@PathVariable UUID id) {
        unlockUserCommandHandler.handle(new UnlockUserCommand(id));
    }

    @PostMapping("/{id}/roles/{role}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void grantRole(@PathVariable UUID id, @PathVariable Role role, @AuthenticationPrincipal Jwt jwt) {
        grantRoleCommandHandler.handle(new GrantRoleCommand(id, role, actorId(jwt)));
    }

    @DeleteMapping("/{id}/roles/{role}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revokeRole(@PathVariable UUID id, @PathVariable Role role, @AuthenticationPrincipal Jwt jwt) {
        revokeRoleCommandHandler.handle(new RevokeRoleCommand(id, role, actorId(jwt)));
    }

    private UUID actorId(Jwt jwt) {
        return UUID.fromString(Objects.requireNonNull(jwt.getSubject(), "JWT subject is required"));
    }

}