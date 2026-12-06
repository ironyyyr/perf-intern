package ru.interns.creditservice.backend.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import ru.interns.creditservice.backend.dto.CreditDtos.CreditFilterRequest;
import ru.interns.creditservice.backend.dto.CreditDtos.LoanView;
import ru.interns.creditservice.backend.service.CreditService;

import java.util.List;

@RestController
public class CreditController {

    private final CreditService creditService;

    public CreditController(CreditService creditService) {
        this.creditService = creditService;
    }

    @PostMapping("/credits/search")
    List<LoanView> searchCredits(@RequestBody CreditFilterRequest filterRequest) {
        return creditService.searchCredits(filterRequest);
    }
}
