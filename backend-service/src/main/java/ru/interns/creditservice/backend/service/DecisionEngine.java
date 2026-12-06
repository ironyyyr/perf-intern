package ru.interns.creditservice.backend.service;

import org.springframework.stereotype.Component;

@Component
public class DecisionEngine {

    public boolean isApproved(int externalCreditsCount) {
        return externalCreditsCount <= 5;
    }
}
