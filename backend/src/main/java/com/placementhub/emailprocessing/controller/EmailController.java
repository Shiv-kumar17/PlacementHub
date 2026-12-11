package com.placementhub.emailprocessing.controller;

import com.placementhub.auth.security.AppUserPrincipal;
import com.placementhub.emailprocessing.dto.EmailDtos.EmailDetail;
import com.placementhub.emailprocessing.dto.EmailDtos.EmailSummary;
import com.placementhub.emailprocessing.dto.EmailDtos.IngestionResult;
import com.placementhub.emailprocessing.dto.EmailDtos.PasteRequest;
import com.placementhub.emailprocessing.service.EmailIngestionService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The signed-in student's emails: paste one in, list them, read one back (as plain text). */
@RestController
@RequestMapping("/api/v1/emails")
public class EmailController {

    private final EmailIngestionService service;

    public EmailController(EmailIngestionService service) {
        this.service = service;
    }

    /** 201 for a newly added email; 200 if the same email was already added (nothing new created). */
    @PostMapping("/paste")
    public ResponseEntity<IngestionResult> paste(@AuthenticationPrincipal AppUserPrincipal me,
            @Valid @RequestBody PasteRequest request) {
        IngestionResult result = service.paste(me.getUserId(), request);
        return ResponseEntity.status(result.duplicate() ? HttpStatus.OK : HttpStatus.CREATED).body(result);
    }

    @GetMapping
    public List<EmailSummary> list(@AuthenticationPrincipal AppUserPrincipal me) {
        return service.list(me.getUserId());
    }

    @GetMapping("/{id}")
    public EmailDetail detail(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable String id) {
        return service.detail(me.getUserId(), id);
    }
}
