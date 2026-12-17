package com.trezora.eventbooking.identity.application.queries;

import com.trezora.eventbooking.identity.application.dtos.AdminUserResponse;
import com.trezora.eventbooking.identity.domain.entities.User;
import com.trezora.eventbooking.identity.persistence.UserRepository;
import com.trezora.eventbooking.identity.persistence.UserSpecifications;
import com.trezora.eventbooking.shared.web.PageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GetUsersQueryHandler {

    private final UserRepository userRepository;

    public PageResponse<AdminUserResponse> handle(GetUsersQuery query) {
        Specification<User> spec = Specification.allOf(
                UserSpecifications.emailContains(query.email()),
                UserSpecifications.hasStatus(query.status()),
                UserSpecifications.hasRole(query.role())
        );
        Page<AdminUserResponse> page = userRepository.findAll(spec, query.pageable()).map(AdminUserResponse::from);
        return PageResponse.from(page);
    }

}
