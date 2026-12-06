package ru.interns.creditservice.backend.dto;

import java.math.BigDecimal;
import java.util.UUID;

public final class OfferDtos {

    private OfferDtos() {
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
}
