package ru.interns.creditservice.backend.dto;

import java.time.LocalDate;
import java.util.UUID;

public final class CustomerDtos {

    private CustomerDtos() {
    }

    public record CustomerView(
            UUID customerUuid,
            String fullName,
            LocalDate birthDate,
            String passportSeries,
            String passportNumber
    ) {
    }
}
