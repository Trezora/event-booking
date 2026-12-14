package com.trezora.eventbooking.identity.api;

import com.trezora.eventbooking.identity.application.RegistrationService;
import com.trezora.eventbooking.identity.application.dtos.RegisterRequest;
import com.trezora.eventbooking.identity.application.dtos.UserResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final RegistrationService registrationService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return registrationService.register(request);
    }

}
