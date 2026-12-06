package ru.interns.creditservice.stub.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.UUID;

final class DeterministicHash {

    private DeterministicHash() {
    }

    static int hashToNonNegativeInt(String seed, UUID clientId, int creditIndex, int historyVariant, String purpose) {
        byte[] digest = digest(seed, clientId, creditIndex, historyVariant, purpose);
        return ((digest[0] & 0xFF) << 24)
                | ((digest[1] & 0xFF) << 16)
                | ((digest[2] & 0xFF) << 8)
                | (digest[3] & 0xFF);
    }

    static int hashMod(String seed, UUID clientId, int creditIndex, int historyVariant, String purpose, int modulo) {
        if (modulo <= 0) {
            throw new IllegalArgumentException("modulo must be positive");
        }
        return Math.floorMod(hashToNonNegativeInt(seed, clientId, creditIndex, historyVariant, purpose), modulo);
    }

    static int hashToPercent(String seed, UUID clientId, int creditIndex, int historyVariant, String purpose) {
        return hashMod(seed, clientId, creditIndex, historyVariant, purpose, 100);
    }

    static UUID deterministicUuid(String seed, UUID clientId, int creditIndex, int historyVariant, String purpose) {
        return UUID.nameUUIDFromBytes(digest(seed, clientId, creditIndex, historyVariant, purpose));
    }

    private static byte[] digest(String seed, UUID clientId, int creditIndex, int historyVariant, String purpose) {
        String payload = seed + "|" + clientId + "|" + creditIndex + "|" + historyVariant + "|" + purpose;
        try {
            return MessageDigest.getInstance("SHA-256").digest(payload.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }
}
