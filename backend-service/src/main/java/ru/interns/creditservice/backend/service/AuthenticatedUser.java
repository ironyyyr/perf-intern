package ru.interns.creditservice.backend.service;

import java.util.UUID;

public record AuthenticatedUser(
        String username,
        UUID customerUuid,
        String customerName
) {
}
