package ru.interns.creditservice.frontend.controller;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ru.interns.creditservice.frontend.dto.BackendDtos.ApplicationFilter;
import ru.interns.creditservice.frontend.dto.BackendDtos.ApplicationView;
import ru.interns.creditservice.frontend.dto.BackendDtos.CabinetUser;
import ru.interns.creditservice.frontend.dto.BackendDtos.CreditFilter;
import ru.interns.creditservice.frontend.dto.BackendDtos.CreateApplicationRequest;
import ru.interns.creditservice.frontend.dto.BackendDtos.CustomerView;
import ru.interns.creditservice.frontend.dto.BackendDtos.LoginRequest;
import ru.interns.creditservice.frontend.dto.BackendDtos.LoginResponse;
import ru.interns.creditservice.frontend.dto.BackendDtos.LoanView;
import ru.interns.creditservice.frontend.dto.BackendDtos.PreapprovedOfferView;
import ru.interns.creditservice.frontend.dto.FormDtos.ApplicationForm;
import ru.interns.creditservice.frontend.dto.FormDtos.CreditFilterForm;
import ru.interns.creditservice.frontend.dto.FormDtos.LoginForm;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Controller
@RequestMapping
public class UiController {

    private static final String SESSION_USER = "cabinetUser";

    private final RestClient restClient;

    public UiController(RestClient restClient) {
        this.restClient = restClient;
    }

    @GetMapping("/")
    String root() {
        return "redirect:/login";
    }

    @GetMapping("/login")
    String loginPage(Model model, HttpSession session) {
        if (session.getAttribute(SESSION_USER) != null) {
            return "redirect:/home";
        }
        if (!model.containsAttribute("loginForm")) {
            model.addAttribute("loginForm", new LoginForm("", ""));
        }
        return "login";
    }

    @PostMapping("/login")
    String doLogin(@Valid @ModelAttribute("loginForm") LoginForm form,
                   BindingResult bindingResult,
                   HttpSession session,
                   Model model) {
        if (bindingResult.hasErrors()) {
            return "login";
        }
        try {
            LoginResponse response = restClient.post()
                    .uri("/login")
                    .body(new LoginRequest(form.username(), form.password()))
                    .retrieve()
                    .body(LoginResponse.class);
            session.setAttribute(SESSION_USER, new CabinetUser(
                    response.username(),
                    response.customerUuid(),
                    response.customerName()
            ));
            return "redirect:/home";
        } catch (HttpClientErrorException exception) {
            model.addAttribute("error", "Неверный логин или пароль");
            return "login";
        }
    }

    @GetMapping("/home")
    String home(Model model, HttpSession session) {
        if (isNotLoggedIn(session)) {
            return "redirect:/login";
        }
        CabinetUser cabinetUser = getCabinetUser(session);
        populateHomeContext(model, cabinetUser);
        model.addAttribute("creditFilterForm", new CreditFilterForm(cabinetUser.customerUuid(), "", null, null, null));
        model.addAttribute("showCreditResults", false);
        return "home";
    }

    @GetMapping("/credits")
    String credits(Model model, HttpSession session) {
        if (isNotLoggedIn(session)) {
            return "redirect:/login";
        }
        CabinetUser cabinetUser = getCabinetUser(session);
        List<LoanView> credits = restClient.get()
                .uri("/customers/{customerUuid}/credits", cabinetUser.customerUuid())
                .retrieve()
                .body(new ParameterizedTypeReference<>() {
                });
        model.addAttribute("title", "Кредиты клиента");
        model.addAttribute("credits", credits);
        return "credits";
    }

    @PostMapping("/credits/search")
    String searchCredits(
            @ModelAttribute CreditFilterForm form,
            Model model,
            HttpSession session
    ) {
        if (isNotLoggedIn(session)) {
            return "redirect:/login";
        }
        CabinetUser cabinetUser = getCabinetUser(session);
        List<LoanView> credits = restClient.post()
                .uri("/credits/search")
                .body(new CreditFilter(
                        cabinetUser.customerUuid(),
                        form.product(),
                        form.dateFrom(),
                        form.dateTo(),
                        form.approved()
                ))
                .retrieve()
                .body(new ParameterizedTypeReference<>() {
                });
        populateHomeContext(model, cabinetUser);
        model.addAttribute("creditFilterForm", new CreditFilterForm(
                cabinetUser.customerUuid(),
                form.product(),
                form.dateFrom(),
                form.dateTo(),
                form.approved()
        ));
        model.addAttribute("credits", credits);
        model.addAttribute("showCreditResults", true);
        return "home";
    }

    @GetMapping("/offers")
    String offers(Model model, HttpSession session) {
        if (isNotLoggedIn(session)) {
            return "redirect:/login";
        }
        CabinetUser cabinetUser = getCabinetUser(session);
        List<PreapprovedOfferView> offers = restClient.get()
                .uri("/customers/{customerUuid}/preapproved-offers", cabinetUser.customerUuid())
                .retrieve()
                .body(new ParameterizedTypeReference<>() {
                });
        model.addAttribute("offers", offers);
        return "offers";
    }

    @GetMapping("/applications")
    String myApplications(Model model, HttpSession session) {
        if (isNotLoggedIn(session)) {
            return "redirect:/login";
        }
        CabinetUser cabinetUser = getCabinetUser(session);
        List<ApplicationView> applications = restClient.post()
                .uri("/applications/search")
                .body(new ApplicationFilter(cabinetUser.customerUuid(), "", "", null, null, true))
                .retrieve()
                .body(new ParameterizedTypeReference<>() {
                });
        model.addAttribute("applications", applications);
        model.addAttribute("title", "Мои заявки");
        return "applications";
    }

    @GetMapping("/applications/new")
    String newApplication(@RequestParam(name = "offerId", required = false) UUID offerId,
                          Model model,
                          HttpSession session) {
        if (isNotLoggedIn(session)) {
            return "redirect:/login";
        }
        CabinetUser cabinetUser = getCabinetUser(session);
        UUID resolvedCustomerUuid = cabinetUser.customerUuid();
        ApplicationForm form = model.containsAttribute("applicationForm")
                ? (ApplicationForm) model.getAttribute("applicationForm")
                : new ApplicationForm(resolvedCustomerUuid, "", null, null, offerId);
        if (offerId != null) {
            PreapprovedOfferView offer = restClient.get()
                    .uri("/preapproved-offers/{offerUuid}", offerId)
                    .retrieve()
                    .body(PreapprovedOfferView.class);
            form = new ApplicationForm(offer.customerUuid(), "Preapproved Loan", offer.creditAmount(), offer.creditTerm(), offer.preapprovedOfferUuid());
        }
        model.addAttribute("applicationForm", form);
        return "application-form";
    }

    @PostMapping("/applications/search")
    String applications(@ModelAttribute ApplicationFilter filter,
                        Model model,
                        HttpSession session) {
        if (isNotLoggedIn(session)) {
            return "redirect:/login";
        }
        CabinetUser cabinetUser = getCabinetUser(session);
        List<ApplicationView> applications = restClient.post()
                .uri("/applications/search")
                .body(new ApplicationFilter(
                        cabinetUser.customerUuid(),
                        filter.product(),
                        filter.status(),
                        filter.createdFrom(),
                        filter.createdTo(),
                        filter.excludePreapproved()
                ))
                .retrieve()
                .body(new ParameterizedTypeReference<>() {
                });
        model.addAttribute("applications", applications);
        model.addAttribute("title", "Мои заявки");
        model.addAttribute("applicationFilter", filter);
        return "applications";
    }

    @PostMapping("/applications")
    String createApplication(@Valid @ModelAttribute("applicationForm") ApplicationForm form,
                             BindingResult bindingResult,
                             HttpSession session,
                             RedirectAttributes redirectAttributes) {
        if (isNotLoggedIn(session)) {
            return "redirect:/login";
        }
        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("org.springframework.validation.BindingResult.applicationForm", bindingResult);
            redirectAttributes.addFlashAttribute("applicationForm", form);
            return "redirect:/applications/new";
        }
        ApplicationView application = restClient.post()
                .uri("/applications")
                .body(new CreateApplicationRequest(form.customerUuid(), form.product(), form.requestedAmount(), form.requestedTerm(), form.preapprovedOfferUuid()))
                .retrieve()
                .body(ApplicationView.class);
        return "redirect:/applications/" + application.applicationUuid();
    }

    @GetMapping("/applications/{applicationUuid}")
    String applicationResult(@PathVariable("applicationUuid") UUID applicationUuid, Model model, HttpSession session) {
        if (isNotLoggedIn(session)) {
            return "redirect:/login";
        }
        ApplicationView applicationView = restClient.get()
                .uri("/applications/{applicationUuid}", applicationUuid)
                .retrieve()
                .body(ApplicationView.class);
        model.addAttribute("applicationView", applicationView);
        model.addAttribute("pendingDecision", "PENDING_BKI".equals(applicationView.status()));
        return "application-result";
    }

    @PostMapping("/logout")
    String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/login";
    }

    private boolean isNotLoggedIn(HttpSession session) {
        return session.getAttribute(SESSION_USER) == null;
    }

    private CabinetUser getCabinetUser(HttpSession session) {
        return (CabinetUser) session.getAttribute(SESSION_USER);
    }

    private void populateHomeContext(Model model, CabinetUser cabinetUser) {
        CustomerView customer = restClient.get()
                .uri("/customers/{customerUuid}", cabinetUser.customerUuid())
                .retrieve()
                .body(CustomerView.class);
        model.addAttribute("user", cabinetUser);
        model.addAttribute("customer", customer);
    }
}
