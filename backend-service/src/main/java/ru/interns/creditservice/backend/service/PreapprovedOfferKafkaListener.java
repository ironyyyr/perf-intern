package ru.interns.creditservice.backend.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import ru.interns.creditservice.backend.messaging.PreapprovedOfferMessages.PreapprovedOfferMessage;

import jakarta.annotation.PostConstruct;

@Component
public class PreapprovedOfferKafkaListener {

    private static final Logger log = LoggerFactory.getLogger(PreapprovedOfferKafkaListener.class);

    private final CreditService creditService;
    private final ObjectMapper objectMapper;
    private final String offerTopic;

    public PreapprovedOfferKafkaListener(
            CreditService creditService,
            ObjectMapper objectMapper,
            @Value("${app.kafka.preapproved-offer-topic}") String offerTopic
    ) {
        this.creditService = creditService;
        this.objectMapper = objectMapper;
        this.offerTopic = offerTopic;
    }

    @PostConstruct
    void logKafkaTopic() {
        log.info("Preapproved offer import listener started. topic={}", offerTopic);
    }

    @KafkaListener(topics = "${app.kafka.preapproved-offer-topic}", groupId = "${spring.kafka.consumer.group-id}")
    public void onPreapprovedOffer(String payload) throws JsonProcessingException {
        PreapprovedOfferMessage message = objectMapper.readValue(payload, PreapprovedOfferMessage.class);
        log.info("Received preapproved offer message. preapprovedOfferUuid={}, customerUuid={}, creditAmount={}",
                message.preapprovedOfferUuid(), message.customerUuid(), message.creditAmount());
        creditService.importPreapprovedOffer(message);
    }
}
