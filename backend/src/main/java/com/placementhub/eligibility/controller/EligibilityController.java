package com.placementhub.eligibility.controller;

import com.placementhub.auth.security.AppUserPrincipal;
import com.placementhub.eligibility.service.EligibilityService;
import com.placementhub.eligibility.service.EligibilityService.Explanation;
import com.placementhub.eligibility.service.EligibilityService.VerdictSummary;
import java.util.List;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class EligibilityController {

    private final EligibilityService service;

    public EligibilityController(EligibilityService service) {
        this.service = service;
    }

    /** Verdicts for all my opportunities (the list page joins them to the opportunity list). */
    @GetMapping("/eligibility")
    public List<VerdictSummary> verdicts(@AuthenticationPrincipal AppUserPrincipal me) {
        return service.verdicts(me.getUserId());
    }

    @GetMapping("/opportunities/{id}/eligibility")
    public Explanation explain(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable String id) {
        return service.explain(me.getUserId(), id);
    }

    @PostMapping("/eligibility/recalculate")
    public Map<String, Integer> recalculate(@AuthenticationPrincipal AppUserPrincipal me) {
        return Map.of("evaluated", service.recalculateAll(me.getUserId()));
    }
}
