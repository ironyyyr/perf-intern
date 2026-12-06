package ru.interns.creditservice.frontend.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public final class FormDtos {

    private FormDtos() {
    }

    public record LoginForm(
            @NotBlank String username,
            @NotBlank String password
    ) {
    }

    public record CreditFilterForm(
            UUID customerUuid,
            String product,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            Boolean approved
    ) {
    }

    public record ApplicationForm(
            @NotNull UUID customerUuid,
            @NotBlank String product,
            @NotNull @DecimalMin("1.00") BigDecimal requestedAmount,
            @NotNull @Positive Integer requestedTerm,
            UUID preapprovedOfferUuid
    ) {
    }
}
