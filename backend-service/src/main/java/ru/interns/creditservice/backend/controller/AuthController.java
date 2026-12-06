package ru.interns.creditservice.backend.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import ru.interns.creditservice.backend.dto.AuthDtos.LoginRequest;
import ru.interns.creditservice.backend.dto.AuthDtos.LoginResponse;
import ru.interns.creditservice.backend.service.AuthenticatedUser;
import ru.interns.creditservice.backend.service.AuthService;

@RestController
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        if (!authService.authenticate(request.username(), request.password())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
        }
        AuthenticatedUser user = authService.getAuthenticatedUser(request.username());
        return ResponseEntity.ok(new LoginResponse(
                user.username(),
                user.customerUuid(),
                user.customerName(),
                "Login successful"
        ));
    }
}
