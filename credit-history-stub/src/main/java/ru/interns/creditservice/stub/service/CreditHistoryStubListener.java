package ru.interns.creditservice.stub.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import jakarta.annotation.PostConstruct;
import ru.interns.creditservice.stub.messaging.CreditHistoryMessages.CreditHistoryRequestMessage;
import ru.interns.creditservice.stub.messaging.CreditHistoryMessages.CreditHistoryResponseMessage;
import ru.interns.creditservice.stub.messaging.CreditHistoryMessages.ExternalCreditRecord;

import java.util.List;

@Component
public class CreditHistoryStubListener {

    private static final Logger log = LoggerFactory.getLogger(CreditHistoryStubListener.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final CreditHistoryGenerator creditHistoryGenerator;
    private final String requestTopic;
    private final String responseTopic;

    public CreditHistoryStubListener(
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            CreditHistoryGenerator creditHistoryGenerator,
            @Value("${app.kafka.credit-history-request-topic}") String requestTopic,
            @Value("${app.kafka.credit-history-response-topic}") String responseTopic
    ) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.creditHistoryGenerator = creditHistoryGenerator;
        this.requestTopic = requestTopic;
        this.responseTopic = responseTopic;
    }

    @PostConstruct
    void logKafkaTopics() {
        log.info("Credit history stub started. requestTopic={}, responseTopic={}", requestTopic, responseTopic);
    }

    @KafkaListener(topics = "${app.kafka.credit-history-request-topic}", groupId = "${spring.kafka.consumer.group-id}")
    public void onRequest(String payload) throws JsonProcessingException {
        CreditHistoryRequestMessage request = objectMapper.readValue(payload, CreditHistoryRequestMessage.class);
        List<ExternalCreditRecord> credits = creditHistoryGenerator.generate(request.customerUuid());
        log.info("Received credit history request. applicationUuid={}, customerUuid={}, creditsCount={}",
                request.applicationUuid(), request.customerUuid(), credits.size());
        CreditHistoryResponseMessage response = new CreditHistoryResponseMessage(
                request.requestId(),
                request.applicationUuid(),
                request.customerUuid(),
                credits
        );
        String responsePayload = objectMapper.writeValueAsString(response);
        kafkaTemplate.send(responseTopic, request.applicationUuid().toString(), responsePayload);
        log.info("Published credit history response. applicationUuid={}, customerUuid={}, creditsCount={}, topic={}",
                request.applicationUuid(), request.customerUuid(), credits.size(), responseTopic);
    }
}
