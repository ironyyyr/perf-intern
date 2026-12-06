package ru.interns.creditservice.backend.messaging;

import java.math.BigDecimal;
import java.util.UUID;

public final class PreapprovedOfferMessages {

    private PreapprovedOfferMessages() {
    }

    public record PreapprovedOfferMessage(
            UUID preapprovedOfferUuid,
            UUID customerUuid,
            BigDecimal creditAmount,
            BigDecimal paymentAmount,
            int creditTerm
    ) {
    }
}
