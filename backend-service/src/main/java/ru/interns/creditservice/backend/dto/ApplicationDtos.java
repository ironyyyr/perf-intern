package ru.interns.creditservice.backend.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public final class ApplicationDtos {

    private ApplicationDtos() {
    }

    public record CreateApplicationRequest(
            @NotNull UUID customerUuid,
            @NotBlank String product,
            @NotNull @DecimalMin("1.00") BigDecimal requestedAmount,
            @Positive int requestedTerm,
            UUID preapprovedOfferUuid
    ) {
    }

    public record ApplicationView(
            UUID applicationUuid,
            UUID customerUuid,
            String customerName,
            String product,
            BigDecimal requestedAmount,
            int requestedTerm,
            String status,
            UUID preapprovedOfferUuid,
            Integer externalCreditsCount,
            String decisionReason,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            LocalDate creditOpenDate,
            LocalDate creditCloseDate
    ) {
    }

    public record ApplicationFilterRequest(
            UUID customerUuid,
            String product,
            String status,
            LocalDate createdFrom,
            LocalDate createdTo,
            Boolean excludePreapproved
    ) {
    }
}
