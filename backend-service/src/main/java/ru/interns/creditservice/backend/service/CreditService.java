package ru.interns.creditservice.backend.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.interns.creditservice.backend.dto.ApplicationDtos.ApplicationView;
import ru.interns.creditservice.backend.dto.ApplicationDtos.ApplicationFilterRequest;
import ru.interns.creditservice.backend.dto.ApplicationDtos.CreateApplicationRequest;
import ru.interns.creditservice.backend.dto.CreditDtos.CreditFilterRequest;
import ru.interns.creditservice.backend.dto.CreditDtos.LoanView;
import ru.interns.creditservice.backend.dto.CustomerDtos.CustomerView;
import ru.interns.creditservice.backend.dto.OfferDtos.PreapprovedOfferView;
import ru.interns.creditservice.backend.messaging.CreditHistoryMessages.CreditHistoryRequestMessage;
import ru.interns.creditservice.backend.messaging.CreditHistoryMessages.CreditHistoryResponseMessage;
import ru.interns.creditservice.backend.messaging.CreditHistoryMessages.ExternalCreditRecord;
import ru.interns.creditservice.backend.messaging.PreapprovedOfferMessages.PreapprovedOfferMessage;
import ru.interns.creditservice.backend.model.ApplicationStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class CreditService {

    private static final Logger log = LoggerFactory.getLogger(CreditService.class);

    private final JdbcTemplate jdbcTemplate;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final DecisionEngine decisionEngine;
    private final String requestTopic;

    private static final RowMapper<CustomerView> CUSTOMER_ROW_MAPPER = (rs, rowNum) -> new CustomerView(
            UUID.fromString(rs.getString("customer_uuid")),
            buildFullName(rs),
            rs.getObject("birth_date", LocalDate.class),
            rs.getString("passport_series"),
            rs.getString("passport_number")
    );

    private static final RowMapper<LoanView> LOAN_ROW_MAPPER = (rs, rowNum) -> new LoanView(
            UUID.fromString(rs.getString("internal_credit_uuid")),
            getNullableUuid(rs, "application_uuid"),
            UUID.fromString(rs.getString("customer_uuid")),
            rs.getString("product"),
            rs.getObject("credit_start_date", LocalDate.class),
            rs.getObject("credit_end_date", LocalDate.class),
            rs.getBigDecimal("payment_amount"),
            rs.getBigDecimal("credit_amount"),
            rs.getBoolean("is_approved")
    );

    private static final RowMapper<PreapprovedOfferView> OFFER_ROW_MAPPER = (rs, rowNum) -> new PreapprovedOfferView(
            UUID.fromString(rs.getString("preapproved_offer_uuid")),
            UUID.fromString(rs.getString("customer_uuid")),
            rs.getBigDecimal("credit_amount"),
            rs.getBigDecimal("payment_amount"),
            rs.getInt("credit_term"),
            rs.getBoolean("is_accepted")
    );

    private static final String APPLICATION_SELECT = """
            select a.application_uuid,
                   a.customer_uuid,
                   concat_ws(' ', c.last_name, c.first_name, c.middle_name) as customer_name,
                   a.product,
                   a.requested_amount,
                   a.requested_term,
                   a.status,
                   a.preapproved_offer_uuid,
                   a.external_credits_count,
                   a.decision_reason,
                   a.created_at,
                   a.updated_at,
                   l.credit_start_date,
                   l.credit_end_date
            from application a
            join customer c on c.customer_uuid = a.customer_uuid
            left join loanstatus l on l.application_uuid = a.application_uuid
            """;

    private static final RowMapper<ApplicationView> APPLICATION_ROW_MAPPER = (rs, rowNum) -> new ApplicationView(
            UUID.fromString(rs.getString("application_uuid")),
            UUID.fromString(rs.getString("customer_uuid")),
            rs.getString("customer_name"),
            rs.getString("product"),
            rs.getBigDecimal("requested_amount"),
            rs.getInt("requested_term"),
            rs.getString("status"),
            getNullableUuid(rs, "preapproved_offer_uuid"),
            getNullableInteger(rs, "external_credits_count"),
            rs.getString("decision_reason"),
            getLocalDateTime(rs, "created_at"),
            getLocalDateTime(rs, "updated_at"),
            getNullableLocalDate(rs, "credit_start_date"),
            getNullableLocalDate(rs, "credit_end_date")
    );

    private static final RowMapper<ExternalCreditRecord> CREDIT_HISTORY_ROW_MAPPER = (rs, rowNum) -> new ExternalCreditRecord(
            UUID.fromString(rs.getString("external_credit_uuid")),
            rs.getObject("credit_open_date", LocalDate.class),
            rs.getObject("credit_close_date", LocalDate.class),
            rs.getBoolean("is_active"),
            rs.getBigDecimal("credit_amount"),
            rs.getBigDecimal("payment_amount")
    );

    public CreditService(
            JdbcTemplate jdbcTemplate,
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            DecisionEngine decisionEngine,
            @Value("${app.kafka.credit-history-request-topic}") String requestTopic
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.decisionEngine = decisionEngine;
        this.requestTopic = requestTopic;
    }

    public List<CustomerView> listCustomers() {
        return jdbcTemplate.query("""
                select customer_uuid,
                       last_name,
                       first_name,
                       middle_name,
                       birth_date,
                       passport_series,
                       passport_number
                from customer
                order by last_name, first_name
                """, CUSTOMER_ROW_MAPPER);
    }

    public CustomerView getCustomerView(UUID customerUuid) {
        return getCustomer(customerUuid);
    }

    public List<LoanView> listCustomerCredits(UUID customerUuid) {
        ensureCustomerExists(customerUuid);
        return jdbcTemplate.query("""
                select internal_credit_uuid,
                       application_uuid,
                       customer_uuid,
                       product,
                       credit_start_date,
                       credit_end_date,
                       payment_amount,
                       credit_amount,
                       is_approved
                from loanstatus
                where customer_uuid = ?
                order by credit_start_date desc, product
                """, LOAN_ROW_MAPPER, customerUuid);
    }

    public List<LoanView> searchCredits(String product, LocalDate dateFrom, LocalDate dateTo, Boolean approved) {
        StringBuilder sql = new StringBuilder("""
                select internal_credit_uuid,
                       application_uuid,
                       customer_uuid,
                       product,
                       credit_start_date,
                       credit_end_date,
                       payment_amount,
                       credit_amount,
                       is_approved
                from loanstatus
                where 1 = 1
                """);
        List<Object> params = new ArrayList<>();

        if (product != null && !product.isBlank()) {
            sql.append(" and lower(product) like lower(?)");
            params.add("%" + product.trim() + "%");
        }
        if (dateFrom != null) {
            sql.append(" and credit_start_date >= ?");
            params.add(dateFrom);
        }
        if (dateTo != null) {
            sql.append(" and credit_end_date <= ?");
            params.add(dateTo);
        }
        if (approved != null) {
            sql.append(" and is_approved = ?");
            params.add(approved);
        }

        sql.append(" order by credit_start_date desc, product");
        return jdbcTemplate.query(sql.toString(), LOAN_ROW_MAPPER, params.toArray());
    }

    public List<LoanView> searchCredits(CreditFilterRequest filterRequest) {
        ensureCustomerExists(filterRequest.customerUuid());
        StringBuilder sql = new StringBuilder("""
                select internal_credit_uuid,
                       application_uuid,
                       customer_uuid,
                       product,
                       credit_start_date,
                       credit_end_date,
                       payment_amount,
                       credit_amount,
                       is_approved
                from loanstatus
                where customer_uuid = ?
                """);
        List<Object> params = new ArrayList<>();
        params.add(filterRequest.customerUuid());

        if (filterRequest.product() != null && !filterRequest.product().isBlank()) {
            sql.append(" and lower(product) like lower(?)");
            params.add("%" + filterRequest.product().trim() + "%");
        }
        if (filterRequest.dateFrom() != null) {
            sql.append(" and credit_start_date >= ?");
            params.add(filterRequest.dateFrom());
        }
        if (filterRequest.dateTo() != null) {
            sql.append(" and credit_end_date <= ?");
            params.add(filterRequest.dateTo());
        }
        if (filterRequest.approved() != null) {
            sql.append(" and is_approved = ?");
            params.add(filterRequest.approved());
        }

        sql.append(" order by credit_start_date desc, product");
        return jdbcTemplate.query(sql.toString(), LOAN_ROW_MAPPER, params.toArray());
    }

    public List<PreapprovedOfferView> listPreapprovedOffers(UUID customerUuid) {
        ensureCustomerExists(customerUuid);
        return jdbcTemplate.query("""
                select preapproved_offer_uuid,
                       customer_uuid,
                       credit_amount,
                       payment_amount,
                       credit_term,
                       is_accepted
                from preapp
                where customer_uuid = ?
                  and is_accepted = false
                order by credit_amount desc
                """, OFFER_ROW_MAPPER, customerUuid);
    }

    public PreapprovedOfferView getPreapprovedOffer(UUID offerUuid) {
        try {
            return jdbcTemplate.queryForObject("""
                    select preapproved_offer_uuid,
                           customer_uuid,
                           credit_amount,
                           payment_amount,
                           credit_term,
                           is_accepted
                    from preapp
                    where preapproved_offer_uuid = ?
                    """, OFFER_ROW_MAPPER, offerUuid);
        } catch (EmptyResultDataAccessException exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Preapproved offer not found");
        }
    }

    @Transactional
    public void importPreapprovedOffer(PreapprovedOfferMessage message) {
        if (message.customerUuid() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "customerUuid is required");
        }
        if (message.creditAmount() == null || message.paymentAmount() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "creditAmount and paymentAmount are required");
        }
        if (message.creditTerm() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "creditTerm must be positive");
        }

        ensureCustomerExists(message.customerUuid());
        UUID offerUuid = message.preapprovedOfferUuid() != null ? message.preapprovedOfferUuid() : UUID.randomUUID();

        int inserted = jdbcTemplate.update("""
                insert into preapp (
                    preapproved_offer_uuid,
                    customer_uuid,
                    credit_amount,
                    payment_amount,
                    credit_term,
                    is_accepted
                ) values (?, ?, ?, ?, ?, false)
                on conflict (preapproved_offer_uuid) do nothing
                """,
                offerUuid,
                message.customerUuid(),
                message.creditAmount(),
                message.paymentAmount(),
                message.creditTerm()
        );

        if (inserted == 0) {
            log.info("Skipped preapproved offer import because offer already exists. preapprovedOfferUuid={}",
                    offerUuid);
            return;
        }

        log.info("Imported preapproved offer. preapprovedOfferUuid={}, customerUuid={}, creditAmount={}, creditTerm={}",
                offerUuid, message.customerUuid(), message.creditAmount(), message.creditTerm());
    }

    @Transactional
    public ApplicationView createApplication(CreateApplicationRequest request) {
        CustomerView customer = getCustomer(request.customerUuid());
        if (request.preapprovedOfferUuid() != null) {
            validateOfferForCustomer(request.preapprovedOfferUuid(), request.customerUuid());
        }

        UUID applicationUuid = UUID.randomUUID();
        LocalDateTime now = LocalDateTime.now();

        jdbcTemplate.update("""
                insert into application (
                    application_uuid,
                    customer_uuid,
                    product,
                    requested_amount,
                    requested_term,
                    status,
                    preapproved_offer_uuid,
                    created_at,
                    updated_at
                ) values (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                applicationUuid,
                request.customerUuid(),
                request.product(),
                request.requestedAmount(),
                request.requestedTerm(),
                ApplicationStatus.PENDING_BKI.name(),
                request.preapprovedOfferUuid(),
                Timestamp.valueOf(now),
                Timestamp.valueOf(now)
        );

        CreditHistoryRequestMessage message = new CreditHistoryRequestMessage(
                UUID.randomUUID(),
                applicationUuid,
                customer.customerUuid(),
                customer.passportSeries(),
                customer.passportNumber(),
                customer.birthDate()
        );

        try {
            String payload = objectMapper.writeValueAsString(message);
            log.info("Publishing credit history request. applicationUuid={}, customerUuid={}, topic={}",
                    applicationUuid, customer.customerUuid(), requestTopic);
            kafkaTemplate.send(requestTopic, applicationUuid.toString(), payload);
            log.info("Credit history request scheduled for send. applicationUuid={}, messageKey={}",
                    applicationUuid, applicationUuid);
        } catch (JsonProcessingException exception) {
            log.error("Failed to serialize credit history request. applicationUuid={}, customerUuid={}",
                    applicationUuid, customer.customerUuid(), exception);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to publish credit history request");
        }

        return getApplication(applicationUuid);
    }

    public ApplicationView getApplication(UUID applicationUuid) {
        try {
            return jdbcTemplate.queryForObject(
                    APPLICATION_SELECT + " where a.application_uuid = ?",
                    APPLICATION_ROW_MAPPER,
                    applicationUuid
            );
        } catch (EmptyResultDataAccessException exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found");
        }
    }

    public List<ApplicationView> listCustomerApplications(ApplicationFilterRequest filterRequest) {
        ensureCustomerExists(filterRequest.customerUuid());

        StringBuilder sql = new StringBuilder(APPLICATION_SELECT + " where a.customer_uuid = ?");
        List<Object> params = new ArrayList<>();
        params.add(filterRequest.customerUuid());

        if (Boolean.TRUE.equals(filterRequest.excludePreapproved())) {
            sql.append(" and a.preapproved_offer_uuid is null");
        }

        if (filterRequest.product() != null && !filterRequest.product().isBlank()) {
            sql.append(" and lower(a.product) like lower(?)");
            params.add("%" + filterRequest.product().trim() + "%");
        }
        if (filterRequest.status() != null && !filterRequest.status().isBlank()) {
            sql.append(" and a.status = ?");
            params.add(filterRequest.status().trim().toUpperCase());
        }
        if (filterRequest.createdFrom() != null) {
            sql.append(" and a.created_at >= ?");
            params.add(Timestamp.valueOf(filterRequest.createdFrom().atStartOfDay()));
        }
        if (filterRequest.createdTo() != null) {
            sql.append(" and a.created_at < ?");
            params.add(Timestamp.valueOf(filterRequest.createdTo().plusDays(1).atStartOfDay()));
        }

        sql.append(" order by a.created_at desc");
        return jdbcTemplate.query(sql.toString(), APPLICATION_ROW_MAPPER, params.toArray());
    }

    @Transactional
    @KafkaListener(topics = "${app.kafka.credit-history-response-topic}", groupId = "${spring.kafka.consumer.group-id}")
    public void handleCreditHistoryResponse(String payload) throws JsonProcessingException {
        CreditHistoryResponseMessage response = objectMapper.readValue(payload, CreditHistoryResponseMessage.class);
        log.info("Received credit history response. applicationUuid={}, customerUuid={}, creditsCount={}",
                response.applicationUuid(), response.customerUuid(), response.credits().size());
        processApplicationDecision(
                response.applicationUuid(),
                response.customerUuid(),
                response.credits(),
                true
        );
    }

    private List<ExternalCreditRecord> findCreditHistoryByCustomer(UUID customerUuid) {
        return jdbcTemplate.query("""
                select external_credit_uuid,
                       credit_open_date,
                       credit_close_date,
                       is_active,
                       credit_amount,
                       payment_amount
                from credithistory
                where customer_uuid = ?
                order by credit_open_date desc
                """, CREDIT_HISTORY_ROW_MAPPER, customerUuid);
    }

    private void replaceCustomerCreditHistory(
            UUID customerUuid,
            UUID applicationUuid,
            List<ExternalCreditRecord> credits
    ) {
        List<ExternalCreditRecord> existingHistory = findCreditHistoryByCustomer(customerUuid);
        if (!historiesEqual(existingHistory, credits)) {
            log.info("Replacing credit history for customer. customerUuid={}, previousCount={}, newCount={}",
                    customerUuid, existingHistory.size(), credits.size());
        }

        jdbcTemplate.update("delete from credithistory where customer_uuid = ?", customerUuid);

        for (ExternalCreditRecord credit : credits) {
            jdbcTemplate.update("""
                    insert into credithistory (
                        external_credit_uuid,
                        customer_uuid,
                        application_uuid,
                        credit_open_date,
                        credit_close_date,
                        is_active,
                        credit_amount,
                        payment_amount
                    ) values (?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    credit.externalCreditUuid(),
                    customerUuid,
                    applicationUuid,
                    credit.creditOpenDate(),
                    credit.creditCloseDate(),
                    credit.active(),
                    credit.creditAmount(),
                    credit.paymentAmount()
            );
        }
    }

    private boolean historiesEqual(List<ExternalCreditRecord> left, List<ExternalCreditRecord> right) {
        if (left.size() != right.size()) {
            return false;
        }
        for (int index = 0; index < left.size(); index++) {
            ExternalCreditRecord existing = left.get(index);
            ExternalCreditRecord incoming = right.get(index);
            if (!existing.externalCreditUuid().equals(incoming.externalCreditUuid())
                    || !existing.creditOpenDate().equals(incoming.creditOpenDate())
                    || !java.util.Objects.equals(existing.creditCloseDate(), incoming.creditCloseDate())
                    || existing.active() != incoming.active()
                    || existing.creditAmount().compareTo(incoming.creditAmount()) != 0
                    || existing.paymentAmount().compareTo(incoming.paymentAmount()) != 0) {
                return false;
            }
        }
        return true;
    }

    private void processApplicationDecision(
            UUID applicationUuid,
            UUID customerUuid,
            List<ExternalCreditRecord> credits,
            boolean persistCreditHistory
    ) {
        int externalCreditsCount = credits.size();
        boolean approved = decisionEngine.isApproved(externalCreditsCount);
        LocalDateTime now = LocalDateTime.now();

        if (persistCreditHistory) {
            replaceCustomerCreditHistory(customerUuid, applicationUuid, credits);
        }

        ApplicationView current = getApplication(applicationUuid);
        String decisionReason = approved
                ? "Approved because external credit history contains " + externalCreditsCount + " credits"
                : "Rejected because external credit history contains " + externalCreditsCount + " credits";
        String status = approved ? ApplicationStatus.APPROVED.name() : ApplicationStatus.REJECTED.name();
        log.info("Application decision calculated. applicationUuid={}, status={}, externalCreditsCount={}, source={}",
                applicationUuid, status, externalCreditsCount, persistCreditHistory ? "kafka" : "database");

        jdbcTemplate.update("""
                update application
                set status = ?,
                    external_credits_count = ?,
                    decision_reason = ?,
                    updated_at = ?
                where application_uuid = ?
                """,
                status,
                externalCreditsCount,
                decisionReason,
                Timestamp.valueOf(now),
                applicationUuid
        );

        jdbcTemplate.update("""
                insert into loanstatus (
                    internal_credit_uuid,
                    application_uuid,
                    customer_uuid,
                    product,
                    credit_start_date,
                    credit_end_date,
                    payment_amount,
                    credit_amount,
                    is_approved
                ) values (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                UUID.randomUUID(),
                applicationUuid,
                customerUuid,
                current.product(),
                now.toLocalDate(),
                now.toLocalDate().plusMonths(current.requestedTerm()),
                calculatePayment(current.requestedAmount(), current.requestedTerm()),
                current.requestedAmount(),
                approved
        );

        if (approved && current.preapprovedOfferUuid() != null) {
            jdbcTemplate.update("""
                    update preapp
                    set is_accepted = true
                    where preapproved_offer_uuid = ?
                    """, current.preapprovedOfferUuid());
        }

        log.info("Application processing completed. applicationUuid={}, finalStatus={}, offerAccepted={}",
                applicationUuid, status, approved && current.preapprovedOfferUuid() != null);
    }

    private void ensureCustomerExists(UUID customerUuid) {
        getCustomer(customerUuid);
    }

    private CustomerView getCustomer(UUID customerUuid) {
        try {
            return jdbcTemplate.queryForObject("""
                    select customer_uuid,
                           last_name,
                           first_name,
                           middle_name,
                           birth_date,
                           passport_series,
                           passport_number
                    from customer
                    where customer_uuid = ?
                    """, CUSTOMER_ROW_MAPPER, customerUuid);
        } catch (EmptyResultDataAccessException exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer not found");
        }
    }

    private void validateOfferForCustomer(UUID offerUuid, UUID customerUuid) {
        Integer count = jdbcTemplate.queryForObject("""
                select count(*)
                from preapp
                where preapproved_offer_uuid = ?
                  and customer_uuid = ?
                  and is_accepted = false
                """, Integer.class, offerUuid, customerUuid);
        if (count == null || count == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Offer is not available for selected customer");
        }
    }

    private BigDecimal calculatePayment(BigDecimal amount, int term) {
        if (term <= 0) {
            return amount;
        }
        return amount.divide(BigDecimal.valueOf(term), 2, RoundingMode.HALF_UP);
    }

    private static UUID getNullableUuid(ResultSet rs, String column) throws SQLException {
        String value = rs.getString(column);
        return value == null ? null : UUID.fromString(value);
    }

    private static Integer getNullableInteger(ResultSet rs, String column) throws SQLException {
        int value = rs.getInt(column);
        return rs.wasNull() ? null : value;
    }

    private static LocalDateTime getLocalDateTime(ResultSet rs, String column) throws SQLException {
        Timestamp timestamp = rs.getTimestamp(column);
        return timestamp == null ? null : timestamp.toLocalDateTime();
    }

    private static LocalDate getNullableLocalDate(ResultSet rs, String column) throws SQLException {
        return rs.getObject(column, LocalDate.class);
    }

    private static String buildFullName(ResultSet rs) throws SQLException {
        return String.join(" ",
                rs.getString("last_name"),
                rs.getString("first_name"),
                rs.getString("middle_name"));
    }
}
