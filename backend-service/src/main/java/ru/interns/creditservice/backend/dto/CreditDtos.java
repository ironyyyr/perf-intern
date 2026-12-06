package ru.interns.creditservice.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public final class CreditDtos {

    private CreditDtos() {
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

    public record CreditFilterRequest(
            UUID customerUuid,
            String product,
            LocalDate dateFrom,
            LocalDate dateTo,
            Boolean approved
    ) {
    }
}
