package com.placementhub.opportunity.controller;

import com.placementhub.auth.security.AppUserPrincipal;
import com.placementhub.opportunity.dto.OpportunityDtos.Detail;
import com.placementhub.opportunity.dto.OpportunityDtos.HistoryItem;
import com.placementhub.opportunity.dto.OpportunityDtos.Summary;
import com.placementhub.opportunity.service.OpportunityCorrectionService;
import com.placementhub.opportunity.service.OpportunityService;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import tools.jackson.databind.JsonNode;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The signed-in student's opportunities. Eligibility verdicts come from {@code /eligibility}. */
@RestController
@RequestMapping("/api/v1/opportunities")
public class OpportunityController {

    private final OpportunityService service;
    private final OpportunityCorrectionService corrections;

    public OpportunityController(OpportunityService service, OpportunityCorrectionService corrections) {
        this.service = service;
        this.corrections = corrections;
    }

    @GetMapping
    public List<Summary> list(@AuthenticationPrincipal AppUserPrincipal me) {
        return service.list(me.getUserId());
    }

    @GetMapping("/{id}")
    public Detail detail(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable String id) {
        return service.detail(me.getUserId(), id);
    }

    /**
     * Student corrections as a JSON Merge Patch (absent = unchanged, null = clear), with the
     * {@code version} last loaded. Returns the updated detail; eligibility is recalculated.
     */
    @PatchMapping(path = "/{id}", consumes = {"application/merge-patch+json", "application/json"})
    public Detail correct(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable String id,
            @RequestBody JsonNode patch) {
        corrections.correct(me.getUserId(), id, patch);
        return service.detail(me.getUserId(), id);
    }

    /** Changes made by follow-up emails (also included in the detail response). */
    @GetMapping("/{id}/history")
    public List<HistoryItem> history(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable String id) {
        return service.history(me.getUserId(), id);
    }
}
