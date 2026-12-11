package com.placementhub.eligibility.service;

import com.placementhub.common.error.Errors;
import com.placementhub.eligibility.domain.EligibilityResult;
import com.placementhub.eligibility.engine.EligibilityEngine;
import com.placementhub.eligibility.engine.EligibilityEngine.Evaluation;
import com.placementhub.eligibility.engine.EligibilityEngine.RuleResult;
import com.placementhub.eligibility.engine.EligibilityEngine.StudentFacts;
import com.placementhub.eligibility.engine.EligibilityEngine.Verdict;
import com.placementhub.eligibility.repository.EligibilityResultRepository;
import com.placementhub.opportunity.dto.OpportunityDtos.RequirementsView;
import com.placementhub.opportunity.event.OpportunityRequirementsChanged;
import com.placementhub.opportunity.service.OpportunityService;
import com.placementhub.profile.dto.ProfileResponse;
import com.placementhub.profile.event.StudentProfileChanged;
import com.placementhub.profile.event.StudentSkillsChanged;
import com.placementhub.profile.service.ProfileService;
import com.placementhub.profile.service.StudentSkillService;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Keeps verdicts current. Listens to events instead of being called, so neither the profile
 * nor the opportunity module depends on eligibility (docs/ARCHITECTURE.md §1). Listeners run
 * inside the publisher's transaction: a profile save and its new verdicts commit together.
 */
@Service
public class EligibilityService {

    private final EligibilityResultRepository repository;
    private final OpportunityService opportunities;
    private final ProfileService profiles;
    private final StudentSkillService skills;
    private final JsonMapper json;
    private final Clock clock;

    public EligibilityService(EligibilityResultRepository repository, OpportunityService opportunities,
            ProfileService profiles, StudentSkillService skills, JsonMapper json, Clock clock) {
        this.repository = repository;
        this.opportunities = opportunities;
        this.profiles = profiles;
        this.skills = skills;
        this.json = json;
        this.clock = clock;
    }

    public record VerdictSummary(String opportunityId, Verdict verdict) {
    }

    public record Explanation(String opportunityId, Verdict verdict, List<RuleResult> rules, Instant computedAt) {
    }

    @EventListener
    public void onRequirementsChanged(OpportunityRequirementsChanged event) {
        Optional<StudentFacts> facts = facts(event.userId());
        if (facts.isEmpty()) {
            return; // no profile yet: computed once the student saves one
        }
        opportunities.requirementsFor(event.userId(), event.opportunityId())
                .ifPresent(requirements -> store(event.userId(), facts.get(), requirements));
    }

    @EventListener
    public void onProfileChanged(StudentProfileChanged event) {
        recalculateAll(event.userId());
    }

    @EventListener
    public void onSkillsChanged(StudentSkillsChanged event) {
        recalculateAll(event.userId());
    }

    /** @return how many opportunities were evaluated */
    @Transactional
    public int recalculateAll(Long userId) {
        Optional<StudentFacts> facts = facts(userId);
        if (facts.isEmpty()) {
            return 0;
        }
        List<RequirementsView> all = opportunities.requirementsForUser(userId);
        all.forEach(requirements -> store(userId, facts.get(), requirements));
        return all.size();
    }

    @Transactional(readOnly = true)
    public List<VerdictSummary> verdicts(Long userId) {
        Map<Long, String> publicIds = opportunities.requirementsForUser(userId).stream()
                .collect(Collectors.toMap(RequirementsView::opportunityId, RequirementsView::publicId));
        return repository.findByUserId(userId).stream()
                .filter(r -> publicIds.containsKey(r.getOpportunityId()))
                .map(r -> new VerdictSummary(publicIds.get(r.getOpportunityId()), r.getVerdict()))
                .toList();
    }

    /** @throws Errors.NotFound for unknown or foreign opportunities, or before a profile exists */
    @Transactional(readOnly = true)
    public Explanation explain(Long userId, String opportunityPublicId) {
        Long id = opportunities.idOf(userId, opportunityPublicId)
                .orElseThrow(() -> new Errors.NotFound("No such opportunity."));
        EligibilityResult result = repository.findByOpportunityIdAndUserId(id, userId)
                .orElseThrow(() -> new Errors.NotFound("Add your academic profile to see whether you're eligible."));
        List<RuleResult> rules = json.readValue(result.getRuleResults(), new TypeReference<List<RuleResult>>() { });
        return new Explanation(opportunityPublicId, result.getVerdict(), rules, result.getComputedAt());
    }

    private void store(Long userId, StudentFacts facts, RequirementsView requirements) {
        Evaluation evaluation = EligibilityEngine.evaluate(facts, requirements);
        EligibilityResult result = repository.findById(requirements.opportunityId())
                .orElseGet(() -> EligibilityResult.newFor(requirements.opportunityId(), userId));
        result.update(evaluation.verdict(), json.writeValueAsString(evaluation.rules()), facts.profileVersion(),
                clock.instant());
        repository.save(result);
    }

    private Optional<StudentFacts> facts(Long userId) {
        return profiles.find(userId).map(p -> toFacts(p, skills.list(userId).stream()
                .map(s -> s.name().toLowerCase(Locale.ROOT)).collect(Collectors.toUnmodifiableSet())));
    }

    private static StudentFacts toFacts(ProfileResponse p, Set<String> skillNames) {
        return new StudentFacts(p.cgpa(), p.class10Percentage(), p.class12Percentage(), p.diplomaPercentage(),
                p.branchCode(), p.branchName(), p.graduationYear(), p.activeBacklogs(), p.historicalBacklogs(),
                skillNames, p.version());
    }
}
