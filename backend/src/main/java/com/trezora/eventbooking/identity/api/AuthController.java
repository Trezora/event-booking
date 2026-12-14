package com.trezora.eventbooking.identity.api;

import com.trezora.eventbooking.identity.application.LoginService;
import com.trezora.eventbooking.identity.application.RegistrationService;
import com.trezora.eventbooking.identity.application.dtos.AuthResponse;
import com.trezora.eventbooking.identity.application.dtos.LoginRequest;
import com.trezora.eventbooking.identity.application.dtos.RegisterRequest;
import com.trezora.eventbooking.identity.application.dtos.UserResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final RegistrationService registrationService;
    private final LoginService loginService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return registrationService.register(request);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        return loginService.login(
                request,
                httpRequest.getHeader("User-Agent"),
                httpRequest.getRemoteAddr()
        );
    }

}
