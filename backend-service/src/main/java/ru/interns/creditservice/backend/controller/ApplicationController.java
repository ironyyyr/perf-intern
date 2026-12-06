package ru.interns.creditservice.backend.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import ru.interns.creditservice.backend.dto.ApplicationDtos.ApplicationFilterRequest;
import ru.interns.creditservice.backend.dto.ApplicationDtos.ApplicationView;
import ru.interns.creditservice.backend.dto.ApplicationDtos.CreateApplicationRequest;
import ru.interns.creditservice.backend.service.CreditService;

import java.util.List;
import java.util.UUID;

@RestController
public class ApplicationController {

    private final CreditService creditService;

    public ApplicationController(CreditService creditService) {
        this.creditService = creditService;
    }

    @PostMapping("/applications")
    ResponseEntity<ApplicationView> createApplication(@Valid @RequestBody CreateApplicationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(creditService.createApplication(request));
    }

    @PostMapping("/applications/search")
    List<ApplicationView> listApplications(@RequestBody ApplicationFilterRequest filterRequest) {
        return creditService.listCustomerApplications(filterRequest);
    }

    @GetMapping("/applications/{applicationUuid}")
    ApplicationView getApplication(@PathVariable("applicationUuid") UUID applicationUuid) {
        return creditService.getApplication(applicationUuid);
    }
}
