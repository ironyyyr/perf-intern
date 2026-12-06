package ru.interns.creditservice.backend.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.kafka.core.KafkaTemplate;
import ru.interns.creditservice.backend.messaging.PreapprovedOfferMessages.PreapprovedOfferMessage;

import java.math.BigDecimal;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PreapprovedOfferImportTests {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    private CreditService creditService;

    @BeforeEach
    void setUp() {
        creditService = new CreditService(
                jdbcTemplate,
                kafkaTemplate,
                new com.fasterxml.jackson.databind.ObjectMapper(),
                new DecisionEngine(),
                "credit-history-request"
        );
    }

    @Test
    void importPreapprovedOfferInsertsNewOffer() {
        UUID customerUuid = UUID.fromString("11111111-1111-1111-1111-111111111111");
        UUID offerUuid = UUID.fromString("aaaaaaa9-aaaa-aaaa-aaaa-aaaaaaaaaaa9");

        when(jdbcTemplate.queryForObject(
                argThat(sql -> sql != null && sql.contains("from customer")),
                org.mockito.ArgumentMatchers.<RowMapper<ru.interns.creditservice.backend.dto.CustomerDtos.CustomerView>>any(),
                eq(customerUuid)
        )).thenReturn(new ru.interns.creditservice.backend.dto.CustomerDtos.CustomerView(
                customerUuid,
                "Иванов Иван Иванович",
                java.time.LocalDate.of(1990, 1, 15),
                "4001",
                "123456"
        ));
        when(jdbcTemplate.update(
                argThat(sql -> sql != null && sql.contains("insert into preapp")),
                eq(offerUuid),
                eq(customerUuid),
                eq(BigDecimal.valueOf(300000)),
                eq(BigDecimal.valueOf(25000)),
                eq(12)
        )).thenReturn(1);

        creditService.importPreapprovedOffer(new PreapprovedOfferMessage(
                offerUuid,
                customerUuid,
                BigDecimal.valueOf(300000),
                BigDecimal.valueOf(25000),
                12
        ));

        verify(jdbcTemplate).update(
                argThat(sql -> sql != null && sql.contains("insert into preapp")),
                eq(offerUuid),
                eq(customerUuid),
                eq(BigDecimal.valueOf(300000)),
                eq(BigDecimal.valueOf(25000)),
                eq(12)
        );
    }
}
