package com.hiretrail.controller.rest;

import com.hiretrail.dto.*;
import com.hiretrail.entity.Source;
import com.hiretrail.security.Identity;
import com.hiretrail.service.*;
import jakarta.validation.Valid;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Stream;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api")
public class WorkspaceApi {
    private final Insights insights;
    private final QuickCapture quickCapture;
    private final Resumes resumes;

    public WorkspaceApi(Insights insights, QuickCapture quickCapture, Resumes resumes) {
        this.insights = insights;
        this.quickCapture = quickCapture;
        this.resumes = resumes;
    }

    @GetMapping("/dashboard")
    Views.Dashboard dashboard(Authentication auth, @RequestParam(required = false) LocalDate from,
        @RequestParam(required = false) LocalDate to, @RequestParam(required = false) Source source) {
        return insights.dashboard(Identity.id(auth), from, to, source);
    }

    @GetMapping("/analytics")
    Views.Analytics analytics(Authentication auth, @RequestParam(required = false) LocalDate from,
        @RequestParam(required = false) LocalDate to, @RequestParam(required = false) Source source) {
        return insights.analytics(Identity.id(auth), from, to, source);
    }

    @GetMapping("/action-center")
    Views.ActionCenter actionCenter(Authentication auth) { return insights.actionCenter(Identity.id(auth)); }

    @GetMapping("/follow-ups")
    List<Views.ApplicationRow> followUps(Authentication auth) {
        var actions = insights.actionCenter(Identity.id(auth));
        return Stream.concat(actions.overdue().stream(), actions.dueToday().stream()).toList();
    }

    @PostMapping(value = "/quick-capture/preview", consumes = MediaType.APPLICATION_JSON_VALUE)
    Views.CapturePreview preview(@Valid @RequestBody Inputs.Capture form) { return quickCapture.preview(form.text()); }

    @PostMapping(value = "/quick-capture/preview", consumes = MediaType.TEXT_PLAIN_VALUE)
    Views.CapturePreview previewText(@RequestBody String text) {
        if (text.isBlank() || text.length() > 20000) {
            throw com.hiretrail.exception.Problem.field("text", "Paste between 1 and 20,000 characters.");
        }
        return quickCapture.preview(text);
    }

    @GetMapping("/resumes")
    List<Views.ResumeRow> resumes(Authentication auth) { return resumes.list(Identity.id(auth)); }

    @PostMapping(value = "/resumes", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    Views.ResumeRow upload(Authentication auth, @RequestParam String label,
        @RequestParam(required = false) LocalDate versionDate, @RequestParam MultipartFile file) throws IOException {
        return resumes.upload(Identity.id(auth), label, versionDate, file);
    }

    @GetMapping("/resumes/{id}/download")
    ResponseEntity<Resource> download(Authentication auth, @PathVariable long id) throws IOException {
        var file = resumes.download(Identity.id(auth), id);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF).cacheControl(CacheControl.noStore())
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                .filename(file.filename(), StandardCharsets.UTF_8).build().toString())
            .body(file.resource());
    }

    @DeleteMapping("/resumes/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteResume(Authentication auth, @PathVariable long id) { resumes.delete(Identity.id(auth), id); }
}
