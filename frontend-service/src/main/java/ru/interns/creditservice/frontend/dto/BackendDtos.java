package ru.interns.creditservice.frontend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public final class BackendDtos {

    private BackendDtos() {
    }

    public record LoginRequest(String username, String password) {
    }

    public record LoginResponse(
            String username,
            UUID customerUuid,
            String customerName,
            String message
    ) {
    }

    public record CreateApplicationRequest(
            UUID customerUuid,
            String product,
            BigDecimal requestedAmount,
            Integer requestedTerm,
            UUID preapprovedOfferUuid
    ) {
    }

    public record CustomerView(
            UUID customerUuid,
            String fullName,
            LocalDate birthDate,
            String passportSeries,
            String passportNumber
    ) {
    }

    public record LoanView(
            UUID internalCreditUuid,
            UUID applicationUuid,
            UUID customerUuid,
            String product,
            LocalDate creditStartDate,
            LocalDate creditEndDate,
            BigDecimal paymentAmount,
            BigDecimal creditAmount,
            boolean approved
    ) {
    }

    public record PreapprovedOfferView(
            UUID preapprovedOfferUuid,
            UUID customerUuid,
            BigDecimal creditAmount,
            BigDecimal paymentAmount,
            int creditTerm,
            boolean accepted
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

    public record CabinetUser(
            String username,
            UUID customerUuid,
            String customerName
    ) {
    }

    public record ApplicationFilter(
            UUID customerUuid,
            String product,
            String status,
            LocalDate createdFrom,
            LocalDate createdTo,
            Boolean excludePreapproved
    ) {
    }

    public record CreditFilter(
            UUID customerUuid,
            String product,
            LocalDate dateFrom,
            LocalDate dateTo,
            Boolean approved
    ) {
    }
}
