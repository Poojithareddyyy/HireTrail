package com.hiretrail.controller.rest;

import com.hiretrail.dto.*;
import com.hiretrail.entity.*;
import com.hiretrail.security.Identity;
import com.hiretrail.service.Applications;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/applications")
public class ApplicationApi {
    private final Applications applications;
    public ApplicationApi(Applications applications) { this.applications = applications; }

    @GetMapping
    Views.PageResult<Views.ApplicationRow> list(Authentication auth, @RequestParam(required = false) String q,
        @RequestParam(required = false) Stage status, @RequestParam(required = false) Source source,
        @RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to,
        @RequestParam(required = false) String metric, @RequestParam(defaultValue = "updated") String sort,
        @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return applications.list(Identity.id(auth), q, status, source, from, to, metric, sort, page, size);
    }

    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    Views.ApplicationRow create(Authentication auth, @Valid @RequestBody Inputs.ApplicationForm data) {
        return applications.create(Identity.id(auth), data);
    }

    @GetMapping("/{id}")
    Views.ApplicationDetail detail(Authentication auth, @PathVariable long id) {
        return applications.detail(Identity.id(auth), id);
    }

    @PutMapping("/{id}")
    Views.ApplicationRow update(Authentication auth, @PathVariable long id, @Valid @RequestBody Inputs.ApplicationForm data) {
        return applications.update(Identity.id(auth), id, data);
    }

    @PatchMapping("/{id}/status")
    Views.ApplicationRow status(Authentication auth, @PathVariable long id, @Valid @RequestBody Inputs.StatusChange data) {
        return applications.changeStatus(Identity.id(auth), id, data);
    }

    @PatchMapping("/{id}/follow-up")
    Views.ApplicationRow followUp(Authentication auth, @PathVariable long id, @RequestBody Inputs.FollowUp data) {
        return applications.followUp(Identity.id(auth), id, data);
    }

    @GetMapping("/{id}/history")
    List<Views.History> history(Authentication auth, @PathVariable long id) {
        return applications.timeline(Identity.id(auth), id);
    }

    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(Authentication auth, @PathVariable long id) { applications.delete(Identity.id(auth), id); }
}
