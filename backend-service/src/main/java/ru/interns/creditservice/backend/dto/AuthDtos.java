package ru.interns.creditservice.backend.dto;

import jakarta.validation.constraints.NotBlank;

import java.util.UUID;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(
            @NotBlank String username,
            @NotBlank String password
    ) {
    }

    public record LoginResponse(
            String username,
            UUID customerUuid,
            String customerName,
            String message
    ) {
    }
}
