package com.hiretrail.controller.rest;

import com.hiretrail.dto.*;
import com.hiretrail.security.Identity;
import com.hiretrail.service.Interviews;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class InterviewApi {
    private final Interviews interviews;
    public InterviewApi(Interviews interviews) { this.interviews = interviews; }

    @GetMapping("/interviews")
    List<Views.InterviewRow> all(Authentication auth) { return interviews.all(Identity.id(auth)); }

    @GetMapping("/interviews/upcoming")
    List<Views.InterviewRow> upcoming(Authentication auth) { return interviews.upcoming(Identity.id(auth)); }

    @GetMapping("/applications/{id}/interviews")
    List<Views.InterviewRow> byApp(Authentication auth, @PathVariable long id) {
        return interviews.byApplication(Identity.id(auth), id);
    }

    @PostMapping("/applications/{id}/interviews") @ResponseStatus(HttpStatus.CREATED)
    Views.InterviewRow create(Authentication auth, @PathVariable long id, @Valid @RequestBody Inputs.InterviewForm form) {
        return interviews.create(Identity.id(auth), id, form);
    }

    @GetMapping("/interviews/{id}")
    Views.InterviewRow details(Authentication auth, @PathVariable long id) {
        return interviews.detail(Identity.id(auth), id);
    }

    @PutMapping("/interviews/{id}")
    Views.InterviewRow update(Authentication auth, @PathVariable long id, @Valid @RequestBody Inputs.InterviewForm form) {
        return interviews.update(Identity.id(auth), id, form);
    }

    @PatchMapping("/interviews/{id}")
    Views.InterviewRow patch(Authentication auth, @PathVariable long id, @RequestBody Inputs.InterviewUpdate form) {
        return interviews.patch(Identity.id(auth), id, form);
    }

    @DeleteMapping("/interviews/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(Authentication auth, @PathVariable long id) { interviews.delete(Identity.id(auth), id); }

    @GetMapping("/interviews/{id}/questions")
    List<Views.Question> roundQuestions(Authentication auth, @PathVariable long id) {
        return interviews.search(Identity.id(auth), id, null, null);
    }

    @PostMapping("/interviews/{id}/questions") @ResponseStatus(HttpStatus.CREATED)
    Views.Question createQuestion(Authentication auth, @PathVariable long id, @Valid @RequestBody Inputs.QuestionForm form) {
        return interviews.createQuestion(Identity.id(auth), id, form);
    }

    @PutMapping("/questions/{id}")
    Views.Question updateQuestion(Authentication auth, @PathVariable long id, @Valid @RequestBody Inputs.QuestionForm form) {
        return interviews.updateQuestion(Identity.id(auth), id, form);
    }

    @DeleteMapping("/questions/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteQuestion(Authentication auth, @PathVariable long id) { interviews.deleteQuestion(Identity.id(auth), id); }

    @GetMapping("/questions")
    List<Views.Question> questions(Authentication auth, @RequestParam(required = false) Long interviewId,
        @RequestParam(required = false) String q, @RequestParam(required = false) String topic) {
        return interviews.search(Identity.id(auth), interviewId, q, topic);
    }
}
