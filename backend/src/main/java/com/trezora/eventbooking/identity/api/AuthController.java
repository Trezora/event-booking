package com.trezora.eventbooking.identity.api;

import com.trezora.eventbooking.identity.application.commands.*;
import com.trezora.eventbooking.identity.application.dtos.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final RegisterUserCommandHandler registerUserCommandHandler;
    private final LoginUserCommandHandler loginUserCommandHandler;
    private final RefreshTokenCommandHandler refreshTokenCommandHandler;
    private final LogoutUserCommandHandler logoutUserCommandHandler;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return registerUserCommandHandler.handle(new RegisterUserCommand(
                request.email(),
                request.password(),
                request.displayName()
        ));
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        return loginUserCommandHandler.handle(new LoginUserCommand(
                request.email(),
                request.password(),
                httpRequest.getRemoteAddr(),
                httpRequest.getHeader(HttpHeaders.USER_AGENT)
        ));
    }

    @PostMapping("/refresh")
    public AuthResponse refresh(@Valid @RequestBody RefreshTokenRequest request, HttpServletRequest http) {
        return refreshTokenCommandHandler.handle(new RefreshTokenCommand(
                request.refreshToken(),
                http.getRemoteAddr(),
                http.getHeader(HttpHeaders.USER_AGENT)
        ));
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody RefreshTokenRequest request) {
        logoutUserCommandHandler.handle(new LogoutUserCommand(request.refreshToken()));
    }

}