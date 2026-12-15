package com.trezora.eventbooking.identity.application;

import com.trezora.eventbooking.identity.application.dtos.RegisterRequest;
import com.trezora.eventbooking.identity.application.dtos.UserResponse;
import com.trezora.eventbooking.identity.domain.entities.User;
import com.trezora.eventbooking.identity.persistence.UserRepository;
import com.trezora.eventbooking.identity.shared.exceptions.EmailAlreadyUsedException;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class RegistrationService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public UserResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();

        if (userRepository.existsByEmail(email)) {
            throw new EmailAlreadyUsedException();
        }

        String passwordHash = passwordEncoder.encode(request.password());

        User user = User.create(email, passwordHash, request.displayName());

        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw new EmailAlreadyUsedException();
        }

        return UserResponse.from(user);
    }
}
