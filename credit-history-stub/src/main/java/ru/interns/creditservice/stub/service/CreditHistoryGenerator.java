package ru.interns.creditservice.stub.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import ru.interns.creditservice.stub.messaging.CreditHistoryMessages.ExternalCreditRecord;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Component
public class CreditHistoryGenerator {

    private static final int ALTERNATIVE_HISTORY_SECOND = 1;
    private static final int REGULAR_HISTORY_VARIANT = 0;
    private static final int ALTERNATIVE_HISTORY_VARIANT = 1;

    private final String seed;

    public CreditHistoryGenerator(@Value("${app.credit-history.seed}") String seed) {
        this.seed = seed;
    }

    public List<ExternalCreditRecord> generate(UUID clientId) {
        return generate(clientId, LocalDateTime.now().getSecond());
    }

    List<ExternalCreditRecord> generate(UUID clientId, int requestSecond) {
//        int historyVariant = requestSecond == ALTERNATIVE_HISTORY_SECOND
//                ? ALTERNATIVE_HISTORY_VARIANT
//                : REGULAR_HISTORY_VARIANT;
        int historyVariant = REGULAR_HISTORY_VARIANT;
        return buildHistory(clientId, historyVariant);
    }

    private List<ExternalCreditRecord> buildHistory(UUID clientId, int historyVariant) {
        if (DeterministicHash.hashToPercent(seed, clientId, -1, historyVariant, "empty-history") < 30) {
            return List.of();
        }

        int creditsCount = 1 + DeterministicHash.hashMod(seed, clientId, -1, historyVariant, "credits-count", 10);
        List<ExternalCreditRecord> credits = new ArrayList<>(creditsCount);

        for (int index = 0; index < creditsCount; index++) {
            int monthsAgo = 1 + DeterministicHash.hashMod(seed, clientId, index, historyVariant, "open-months", 120);
            LocalDate openDate = LocalDate.now().minusMonths(monthsAgo);
            boolean active = DeterministicHash.hashMod(seed, clientId, index, historyVariant, "active", 2) == 0;
            long creditAmount = 100_000L + DeterministicHash.hashMod(seed, clientId, index, historyVariant, "amount", 400_000);
            long paymentAmount = 5_000L + DeterministicHash.hashMod(seed, clientId, index, historyVariant, "payment", 20_000);

            credits.add(new ExternalCreditRecord(
                    DeterministicHash.deterministicUuid(seed, clientId, index, historyVariant, "credit-uuid"),
                    openDate,
                    active ? null : openDate.plusMonths(12),
                    active,
                    BigDecimal.valueOf(creditAmount),
                    BigDecimal.valueOf(paymentAmount)
            ));
        }

        credits.sort(Comparator.comparing(ExternalCreditRecord::creditOpenDate).reversed());
        return credits;
    }
}
