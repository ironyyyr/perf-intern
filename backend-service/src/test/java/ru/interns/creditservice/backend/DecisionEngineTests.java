package ru.interns.creditservice.backend;

import org.junit.jupiter.api.Test;
import ru.interns.creditservice.backend.service.DecisionEngine;

import static org.assertj.core.api.Assertions.assertThat;

class DecisionEngineTests {

    private final DecisionEngine decisionEngine = new DecisionEngine();

    @Test
    void approvesWhenExternalCreditsCountIsFive() {
        assertThat(decisionEngine.isApproved(5)).isTrue();
    }

    @Test
    void approvesWhenExternalCreditsCountIsLessThanFive() {
        assertThat(decisionEngine.isApproved(2)).isTrue();
    }

    @Test
    void rejectsWhenExternalCreditsCountIsGreaterThanFive() {
        assertThat(decisionEngine.isApproved(6)).isFalse();
    }
}
