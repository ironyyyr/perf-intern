package ru.interns.creditservice.backend.service;

import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;

@Service
public class AuthService {

    private static final Map<String, UserCredentials> USERS = Map.of(
            "ivanov", new UserCredentials("ivan123", UUID.fromString("11111111-1111-1111-1111-111111111111"), "Иванов Иван Иванович"),
            "petrova", new UserCredentials("petrova123", UUID.fromString("22222222-2222-2222-2222-222222222222"), "Петрова Анна Сергеевна"),
            "sidorov", new UserCredentials("sidorov123", UUID.fromString("33333333-3333-3333-3333-333333333333"), "Сидоров Павел Алексеевич")
    );

    public boolean authenticate(String username, String password) {
        return USERS.containsKey(username) && USERS.get(username).password().equals(password);
    }

    public AuthenticatedUser getAuthenticatedUser(String username) {
        UserCredentials credentials = USERS.get(username);
        if (credentials == null) {
            throw new IllegalArgumentException("Unknown user: " + username);
        }
        return new AuthenticatedUser(username, credentials.customerUuid(), credentials.customerName());
    }

    private record UserCredentials(
            String password,
            UUID customerUuid,
            String customerName
    ) {
    }
}
