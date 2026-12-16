package com.trezora.eventbooking.identity.api;

import com.trezora.eventbooking.identity.application.dtos.UserResponse;
import com.trezora.eventbooking.identity.application.queries.GetUsersQuery;
import com.trezora.eventbooking.identity.application.queries.GetUsersQueryHandler;
import com.trezora.eventbooking.identity.domain.enums.Role;
import com.trezora.eventbooking.identity.domain.enums.UserStatus;
import com.trezora.eventbooking.shared.web.PageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

    private final GetUsersQueryHandler getUsersQueryHandler;

    @GetMapping
    public PageResponse<UserResponse> getUsers(
            @RequestParam(required = false) String email,
            @RequestParam(required = false) UserStatus status,
            @RequestParam(required = false) Role role,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return getUsersQueryHandler.handle(new GetUsersQuery(email, status, role, pageable));
    }
}