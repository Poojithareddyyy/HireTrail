package com.hiretrail.controller.mvc;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hiretrail.dto.*;
import com.hiretrail.entity.*;
import com.hiretrail.exception.Problem;
import com.hiretrail.security.*;
import com.hiretrail.service.*;
import jakarta.validation.Valid;
import java.time.*;
import java.util.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;

@Controller
public class Pages {
    private final Accounts accounts;
    private final Applications applications;
    private final Interviews interviews;
    private final Resumes resumes;
    private final Insights insights;
    private final TokenService tokens;
    private final ObjectMapper json;
    private final CareerRecords careerRecords;

    public Pages(Accounts accounts, Applications applications, Interviews interviews, Resumes resumes,
                 Insights insights, TokenService tokens, ObjectMapper json, CareerRecords careerRecords) {
        this.accounts = accounts;
        this.applications = applications;
        this.interviews = interviews;
        this.resumes = resumes;
        this.insights = insights;
        this.tokens = tokens;
        this.json = json;
        this.careerRecords = careerRecords;
    }

    @GetMapping("/")
    ModelAndView home(Authentication auth) {
        return new ModelAndView("home").addObject("signedIn", auth != null);
    }

    @GetMapping("/login")
    ModelAndView login(Authentication auth) {
        return new ModelAndView(auth == null ? "login" : "redirect:/dashboard");
    }

    @GetMapping("/register")
    ModelAndView register(Authentication auth) {
        return auth == null ? registration(new Inputs.Registration("", "", ""), null, Map.of())
            : new ModelAndView("redirect:/dashboard");
    }

    @PostMapping("/register")
    ModelAndView register(@Valid @ModelAttribute Inputs.Registration form, BindingResult errors, Authentication auth) {
        if (auth != null) return new ModelAndView("redirect:/dashboard");
        if (errors.hasErrors()) {
            Map<String, String> fields = new LinkedHashMap<>();
            errors.getFieldErrors().forEach(e -> fields.putIfAbsent(e.getField(), e.getDefaultMessage()));
            return registration(form, "Check the highlighted fields.", fields);
        }
        try {
            accounts.register(form);
        } catch (Problem p) {
            return registration(form, p.getMessage(), p.fields);
        } catch (DataIntegrityViolationException p) {
            return registration(form, "An account already uses this email.", Map.of());
        }
        return new ModelAndView("redirect:/login?registered");
    }

    private ModelAndView registration(Inputs.Registration form, String message, Map<String, String> fields) {
        return new ModelAndView("register").addObject("form", form).addObject("message", message).addObject("fields", fields);
    }

    @PostMapping("/auth/token")
    @ResponseBody
    ResponseEntity<Views.Token> token(Authentication auth) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(tokens.issue(Identity.id(auth)));
    }

    @GetMapping("/dashboard")
    ModelAndView dashboard(Authentication auth, @RequestParam(required = false) LocalDate from,
        @RequestParam(required = false) LocalDate to, @RequestParam(required = false) Source source) {
        var data = insights.dashboard(Identity.id(auth), from, to, source);
        return workspace(auth, "dashboard", "Dashboard", "dashboard", data)
            .addObject("summary", data).addObject("upcomingInterviews", data.upcomingInterviews());
    }

    @GetMapping("/applications")
    ModelAndView applications(Authentication auth, @RequestParam(required = false) String q,
        @RequestParam(required = false) Stage status, @RequestParam(required = false) Source source,
        @RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to,
        @RequestParam(required = false) String metric, @RequestParam(defaultValue = "updated") String sort,
        @RequestParam(defaultValue = "0") int page) {
        var data = applications.list(Identity.id(auth), q, status, source, from, to, metric, sort, page, 20);
        return workspace(auth, "applications", "Applications", "applications", data).addObject("result", data);
    }

    @GetMapping("/applications/new")
    ModelAndView newApplication(Authentication auth) {
        return workspace(auth, "application-form", "New application", "applications",
            Map.of("resumes", resumes.list(Identity.id(auth))));
    }

    @GetMapping("/applications/{id}/edit")
    ModelAndView editApplication(Authentication auth, @PathVariable long id) {
        long owner = Identity.id(auth);
        var detail = applications.detail(owner, id);
        return workspace(auth, "application-form", "Edit application", "applications",
            Map.of("application", detail.application(), "resumes", resumes.list(owner)));
    }

    @GetMapping("/applications/{id}")
    ModelAndView application(Authentication auth, @PathVariable long id) {
        var detail = applications.detail(Identity.id(auth), id);
        return workspace(auth, "application", detail.application().company(), "applications", detail)
            .addObject("trackedApplication", detail.application());
    }

    @GetMapping("/interviews")
    ModelAndView interviews(Authentication auth) {
        return workspace(auth, "interviews", "Interviews", "interviews", interviews.all(Identity.id(auth)));
    }

    @GetMapping("/interviews/{id}")
    ModelAndView interview(Authentication auth, @PathVariable long id) {
        long owner = Identity.id(auth);
        var data = interviews.detail(owner, id);
        return workspace(auth, "interview", data.roundName(), "interviews",
            Map.of("interview", data, "questions", interviews.search(owner, id, null, null)));
    }

    @GetMapping("/knowledge-bank")
    ModelAndView knowledge(Authentication auth, @RequestParam(required = false) Long interviewId,
        @RequestParam(required = false) String q, @RequestParam(required = false) String topic) {
        long owner = Identity.id(auth);
        return workspace(auth, "knowledge", "Knowledge bank", "knowledge-bank",
            Map.of("questions", interviews.search(owner, interviewId, q, topic), "interviews", interviews.all(owner)));
    }

    @GetMapping("/resumes")
    ModelAndView resumes(Authentication auth) {
        return workspace(auth, "resumes", "Resumes", "resumes", resumes.list(Identity.id(auth)));
    }

    @GetMapping("/analytics")
    ModelAndView analytics(Authentication auth, @RequestParam(required = false) LocalDate from,
        @RequestParam(required = false) LocalDate to, @RequestParam(required = false) Source source) {
        return workspace(auth, "analytics", "Analytics", "analytics", insights.analytics(Identity.id(auth), from, to, source));
    }

    @GetMapping("/action-center")
    ModelAndView actions(Authentication auth) {
        return workspace(auth, "actions", "Action center", "action-center", insights.actionCenter(Identity.id(auth)));
    }

    @GetMapping("/quick-capture")
    ModelAndView capture(Authentication auth) {
        return workspace(auth, "capture", "Quick capture", "quick-capture", Map.of());
    }

    @GetMapping("/profile")
    ModelAndView profile(Authentication auth) {
        return workspace(auth, "profile", "Profile", "profile", accounts.get(Identity.id(auth)));
    }

    @GetMapping("/resumes/{id}/download")
    ResponseEntity<org.springframework.core.io.Resource> download(Authentication auth, @PathVariable long id)
        throws java.io.IOException {
        var file = resumes.download(Identity.id(auth), id);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF).cacheControl(CacheControl.noStore())
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                .filename(file.filename(), java.nio.charset.StandardCharsets.UTF_8).build().toString())
            .body(file.resource());
    }

    @GetMapping("/referrals")
    ModelAndView referrals(Authentication auth) {
        return workspace(auth, "referrals", "Referrals", "referrals", careerRecords.referrals(Identity.id(auth)));
    }

    @GetMapping("/offers")
    ModelAndView offers(Authentication auth) {
        return workspace(auth, "offers", "Offers", "offers", careerRecords.offers(Identity.id(auth), null));
    }

    @GetMapping("/applications/import")
    ModelAndView importApplications(Authentication auth) {
        return workspace(auth, "import", "Import applications", "applications", Map.of());
    }

    private ModelAndView workspace(Authentication auth, String screen, String title, String navigation, Object data) {
        String initial;
        try {
            initial = json.writeValueAsString(data);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Could not render workspace data.", ex);
        }
        Views.User user = accounts.get(Identity.id(auth));
        return new ModelAndView(screen).addObject("screen", screen).addObject("title", title)
            .addObject("navigation", navigation).addObject("user", user).addObject("initial", initial)
            .addObject("today", LocalDate.now(ZoneId.of(user.timezone())));
    }

    @ExceptionHandler(Problem.class)
    ModelAndView friendlyError(Problem p) {
        ModelAndView response = new ModelAndView("error/friendly").addObject("errorMessage", p.getMessage())
            .addObject("errorStatus", p.status.value());
        response.setStatus(p.status);
        return response;
    }
}
