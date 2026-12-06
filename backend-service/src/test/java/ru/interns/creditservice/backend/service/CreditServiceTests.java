package ru.interns.creditservice.backend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.kafka.core.KafkaTemplate;
import ru.interns.creditservice.backend.dto.ApplicationDtos.ApplicationView;
import ru.interns.creditservice.backend.dto.ApplicationDtos.CreateApplicationRequest;
import ru.interns.creditservice.backend.dto.CustomerDtos.CustomerView;
import ru.interns.creditservice.backend.messaging.CreditHistoryMessages.CreditHistoryResponseMessage;
import ru.interns.creditservice.backend.messaging.CreditHistoryMessages.ExternalCreditRecord;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CreditServiceTests {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    private CreditService creditService;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        creditService = new CreditService(
                jdbcTemplate,
                kafkaTemplate,
                objectMapper,
                new DecisionEngine(),
                "credit-history-request"
        );
    }

    @Test
    void handleCreditHistoryResponseApprovesApplicationAndAcceptsOffer() throws Exception {
        UUID applicationUuid = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
        UUID customerUuid = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");
        UUID offerUuid = UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc");

        ApplicationView currentApplication = new ApplicationView(
                applicationUuid,
                customerUuid,
                "Иванов Иван Иванович",
                "Consumer Loan",
                BigDecimal.valueOf(240000),
                12,
                "PENDING_BKI",
                offerUuid,
                null,
                null,
                LocalDateTime.now(),
                LocalDateTime.now(),
                null,
                null
        );

        when(jdbcTemplate.queryForObject(
                argThat(sql -> sql.contains("from application a")),
                org.mockito.ArgumentMatchers.<RowMapper<ApplicationView>>any(),
                eq(applicationUuid)
        )).thenReturn(currentApplication);

        when(jdbcTemplate.query(
                argThat(sql -> sql != null && sql.contains("from credithistory")),
                org.mockito.ArgumentMatchers.<RowMapper<ExternalCreditRecord>>any(),
                eq(customerUuid)
        )).thenReturn(List.of());

        CreditHistoryResponseMessage response = new CreditHistoryResponseMessage(
                UUID.randomUUID(),
                applicationUuid,
                customerUuid,
                List.of(
                        new ExternalCreditRecord(UUID.randomUUID(), LocalDate.now().minusMonths(10), LocalDate.now().minusMonths(1), false, BigDecimal.valueOf(100000), BigDecimal.valueOf(10000)),
                        new ExternalCreditRecord(UUID.randomUUID(), LocalDate.now().minusMonths(6), null, true, BigDecimal.valueOf(150000), BigDecimal.valueOf(12000))
                )
        );

        creditService.handleCreditHistoryResponse(objectMapper.writeValueAsString(response));

        verify(jdbcTemplate).update("delete from credithistory where customer_uuid = ?", customerUuid);
        verify(jdbcTemplate, times(2)).update(
                argThat(sql -> sql.contains("insert into credithistory")),
                any(), any(), any(), any(), any(), any(), any(), any()
        );
        verify(jdbcTemplate).update(
                argThat(sql -> sql.contains("update application")),
                eq("APPROVED"),
                eq(2),
                argThat(reason -> reason.toString().contains("2 credits")),
                any(),
                eq(applicationUuid)
        );
        verify(jdbcTemplate).update(
                argThat(sql -> sql.contains("insert into loanstatus")),
                any(), eq(applicationUuid), eq(customerUuid), eq("Consumer Loan"), any(), any(), any(), eq(BigDecimal.valueOf(240000)), eq(true)
        );
        verify(jdbcTemplate).update(
                argThat(sql -> sql.contains("update preapp")),
                eq(offerUuid)
        );
    }

    @Test
    void handleCreditHistoryResponseRejectsApplicationWithoutAcceptingOffer() throws Exception {
        UUID applicationUuid = UUID.fromString("dddddddd-dddd-dddd-dddd-dddddddddddd");
        UUID customerUuid = UUID.fromString("eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee");

        ApplicationView currentApplication = new ApplicationView(
                applicationUuid,
                customerUuid,
                "Петрова Анна Сергеевна",
                "Auto Loan",
                BigDecimal.valueOf(800000),
                24,
                "PENDING_BKI",
                null,
                null,
                null,
                LocalDateTime.now(),
                LocalDateTime.now(),
                null,
                null
        );

        when(jdbcTemplate.queryForObject(
                argThat(sql -> sql.contains("from application a")),
                org.mockito.ArgumentMatchers.<RowMapper<ApplicationView>>any(),
                eq(applicationUuid)
        )).thenReturn(currentApplication);

        when(jdbcTemplate.query(
                argThat(sql -> sql != null && sql.contains("from credithistory")),
                org.mockito.ArgumentMatchers.<RowMapper<ExternalCreditRecord>>any(),
                eq(customerUuid)
        )).thenReturn(List.of());

        List<ExternalCreditRecord> manyCredits = List.of(
                new ExternalCreditRecord(UUID.randomUUID(), LocalDate.now().minusMonths(12), LocalDate.now().minusMonths(2), false, BigDecimal.valueOf(100000), BigDecimal.valueOf(8000)),
                new ExternalCreditRecord(UUID.randomUUID(), LocalDate.now().minusMonths(11), LocalDate.now().minusMonths(1), false, BigDecimal.valueOf(110000), BigDecimal.valueOf(8100)),
                new ExternalCreditRecord(UUID.randomUUID(), LocalDate.now().minusMonths(10), null, true, BigDecimal.valueOf(120000), BigDecimal.valueOf(8200)),
                new ExternalCreditRecord(UUID.randomUUID(), LocalDate.now().minusMonths(9), null, true, BigDecimal.valueOf(130000), BigDecimal.valueOf(8300)),
                new ExternalCreditRecord(UUID.randomUUID(), LocalDate.now().minusMonths(8), null, true, BigDecimal.valueOf(140000), BigDecimal.valueOf(8400)),
                new ExternalCreditRecord(UUID.randomUUID(), LocalDate.now().minusMonths(7), null, true, BigDecimal.valueOf(150000), BigDecimal.valueOf(8500))
        );

        CreditHistoryResponseMessage response = new CreditHistoryResponseMessage(
                UUID.randomUUID(),
                applicationUuid,
                customerUuid,
                manyCredits
        );

        creditService.handleCreditHistoryResponse(objectMapper.writeValueAsString(response));

        verify(jdbcTemplate).update("delete from credithistory where customer_uuid = ?", customerUuid);
        verify(jdbcTemplate).update(
                argThat(sql -> sql.contains("update application")),
                eq("REJECTED"),
                eq(6),
                argThat(reason -> reason.toString().contains("6 credits")),
                any(),
                eq(applicationUuid)
        );
        verify(jdbcTemplate).update(
                argThat(sql -> sql.contains("insert into loanstatus")),
                any(), eq(applicationUuid), eq(customerUuid), eq("Auto Loan"), any(), any(), any(), eq(BigDecimal.valueOf(800000)), eq(false)
        );
        verify(jdbcTemplate, never()).update(
                argThat(sql -> sql.contains("update preapp")),
                any(Object.class)
        );
    }

    @Test
    void createApplicationPublishesToKafkaWhenCreditHistoryMissing() {
        UUID customerUuid = UUID.fromString("22222222-2222-2222-2222-222222222222");
        UUID applicationUuid = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");

        CustomerView customer = new CustomerView(
                customerUuid,
                "Петрова Анна Сергеевна",
                LocalDate.of(1992, 2, 2),
                "4321",
                "098765"
        );

        ApplicationView pendingApplication = new ApplicationView(
                applicationUuid,
                customerUuid,
                "Петрова Анна Сергеевна",
                "Auto Loan",
                BigDecimal.valueOf(500000),
                24,
                "PENDING_BKI",
                null,
                null,
                null,
                LocalDateTime.now(),
                LocalDateTime.now(),
                null,
                null
        );

        when(jdbcTemplate.queryForObject(
                anyString(),
                org.mockito.ArgumentMatchers.<RowMapper<Object>>any(),
                any()
        )).thenAnswer(invocation -> {
            String sql = invocation.getArgument(0);
            if (sql.contains("from customer")) {
                return customer;
            }
            if (sql.contains("from application a")) {
                return pendingApplication;
            }
            throw new IllegalStateException("Unexpected query: " + sql);
        });

        CreateApplicationRequest request = new CreateApplicationRequest(
                customerUuid,
                "Auto Loan",
                BigDecimal.valueOf(500000),
                24,
                null
        );

        ApplicationView result = creditService.createApplication(request);

        verify(kafkaTemplate).send(eq("credit-history-request"), anyString(), anyString());
        verify(jdbcTemplate, never()).update(
                argThat(sql -> sql != null && sql.contains("update application") && sql.contains("set status = ?")),
                eq("APPROVED"),
                any(),
                any(),
                any(),
                any()
        );
        org.junit.jupiter.api.Assertions.assertEquals("PENDING_BKI", result.status());
    }
}
