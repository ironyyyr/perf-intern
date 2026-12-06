package ru.interns.creditservice.backend.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.interns.creditservice.backend.dto.CreditDtos.LoanView;
import ru.interns.creditservice.backend.dto.CustomerDtos.CustomerView;
import ru.interns.creditservice.backend.dto.OfferDtos.PreapprovedOfferView;
import ru.interns.creditservice.backend.service.CreditService;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/customers")
public class CustomerController {

    private final CreditService creditService;

    public CustomerController(CreditService creditService) {
        this.creditService = creditService;
    }

    @GetMapping
    List<CustomerView> listCustomers() {
        return creditService.listCustomers();
    }

    @GetMapping("/{customerUuid}")
    CustomerView getCustomer(@PathVariable("customerUuid") UUID customerUuid) {
        return creditService.getCustomerView(customerUuid);
    }

    @GetMapping("/{customerUuid}/credits")
    List<LoanView> getCustomerCredits(@PathVariable("customerUuid") UUID customerUuid) {
        return creditService.listCustomerCredits(customerUuid);
    }

    @GetMapping("/{customerUuid}/preapproved-offers")
    List<PreapprovedOfferView> getPreapprovedOffers(@PathVariable("customerUuid") UUID customerUuid) {
        return creditService.listPreapprovedOffers(customerUuid);
    }
}
