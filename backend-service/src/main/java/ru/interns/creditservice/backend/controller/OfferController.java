package ru.interns.creditservice.backend.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import ru.interns.creditservice.backend.dto.OfferDtos.PreapprovedOfferView;
import ru.interns.creditservice.backend.service.CreditService;

import java.util.UUID;

@RestController
public class OfferController {

    private final CreditService creditService;

    public OfferController(CreditService creditService) {
        this.creditService = creditService;
    }

    @GetMapping("/preapproved-offers/{offerUuid}")
    PreapprovedOfferView getOffer(@PathVariable("offerUuid") UUID offerUuid) {
        return creditService.getPreapprovedOffer(offerUuid);
    }
}
