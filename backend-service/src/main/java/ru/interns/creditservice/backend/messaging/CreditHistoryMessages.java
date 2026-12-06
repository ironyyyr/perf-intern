package ru.interns.creditservice.backend.messaging;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class CreditHistoryMessages {

    private CreditHistoryMessages() {
    }

    public record CreditHistoryRequestMessage(
            UUID requestId,
            UUID applicationUuid,
            UUID customerUuid,
            String passportSeries,
            String passportNumber,
            LocalDate birthDate
    ) {
    }

    public record CreditHistoryResponseMessage(
            UUID requestId,
            UUID applicationUuid,
            UUID customerUuid,
            List<ExternalCreditRecord> credits
    ) {
    }

    public record ExternalCreditRecord(
            UUID externalCreditUuid,
            LocalDate creditOpenDate,
            LocalDate creditCloseDate,
            boolean active,
            BigDecimal creditAmount,
            BigDecimal paymentAmount
    ) {
    }
}
