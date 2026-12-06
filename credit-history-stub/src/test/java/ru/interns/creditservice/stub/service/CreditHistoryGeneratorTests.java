package ru.interns.creditservice.stub.service;

import org.junit.jupiter.api.Test;
import ru.interns.creditservice.stub.messaging.CreditHistoryMessages.ExternalCreditRecord;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CreditHistoryGeneratorTests {

    private static final String SEED = "training-seed";
    private final CreditHistoryGenerator generator = new CreditHistoryGenerator(SEED);

    @Test
    void generatesSameRegularHistoryForDifferentRequestSeconds() {
        UUID clientId = UUID.fromString("22222222-2222-2222-2222-222222222222");

        List<ExternalCreditRecord> first = generator.generate(clientId, 0);
        List<ExternalCreditRecord> second = generator.generate(clientId, 17);
        List<ExternalCreditRecord> third = generator.generate(clientId, 59);

        assertEquals(first, second);
        assertEquals(first, third);
    }

    @Test
    void generatesAlternativeHistoryWhenRequestSecondMatchesConstant() {
        UUID clientId = UUID.fromString("22222222-2222-2222-2222-222222222222");

        List<ExternalCreditRecord> regular = generator.generate(clientId, 0);
        List<ExternalCreditRecord> alternative = generator.generate(clientId, 1);
        List<ExternalCreditRecord> repeatedAlternative = generator.generate(clientId, 1);

        assertNotEquals(regular, alternative);
        assertEquals(alternative, repeatedAlternative);
    }

    @Test
    void generatesBetweenOneAndTenCreditsForNonEmptyClients() {
        UUID clientId = UUID.fromString("11111111-1111-1111-1111-111111111111");

        for (int requestSecond = 0; requestSecond < 60; requestSecond++) {
            List<ExternalCreditRecord> credits = generator.generate(clientId, requestSecond);
            if (!credits.isEmpty()) {
                assertTrue(credits.size() >= 1 && credits.size() <= 10);
            }
        }
    }

    @Test
    void sortsCreditsByOpenDateDescending() {
        UUID clientId = UUID.fromString("33333333-3333-3333-3333-333333333333");

        List<ExternalCreditRecord> credits = generator.generate(clientId, 42);
        for (int index = 1; index < credits.size(); index++) {
            assertTrue(!credits.get(index - 1).creditOpenDate().isBefore(credits.get(index).creditOpenDate()));
        }
    }

    @Test
    void aboutThirtyPercentOfClientsHaveEmptyHistory() {
        Set<UUID> clientIds = new HashSet<>();
        for (int index = 0; index < 200; index++) {
            clientIds.add(UUID.nameUUIDFromBytes(("client-" + index).getBytes()));
        }

        long emptyCount = clientIds.stream()
                .filter(clientId -> generator.generate(clientId, 15).isEmpty())
                .count();

        assertTrue(emptyCount >= 40 && emptyCount <= 80, "emptyCount=" + emptyCount);
    }
}
