package com.placementhub.profile.service;

import com.placementhub.catalog.domain.SkillNames;
import com.placementhub.catalog.dto.SkillView;
import com.placementhub.catalog.service.CatalogService;
import com.placementhub.common.error.Errors;
import com.placementhub.common.error.Errors.FieldIssue;
import com.placementhub.profile.domain.SkillSource;
import com.placementhub.profile.domain.StudentSkill;
import com.placementhub.profile.dto.StudentSkillDtos.Entry;
import com.placementhub.profile.dto.StudentSkillDtos.Response;
import com.placementhub.profile.repository.StudentSkillRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.placementhub.profile.event.StudentSkillsChanged;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A student's skills. Names must resolve to the shared dictionary (canonical name or alias):
 * free-text skills would never match company requirements, which use the same dictionary.
 */
@Service
public class StudentSkillService {

    private final StudentSkillRepository repository;
    private final CatalogService catalogService;
    private final ApplicationEventPublisher events;

    public StudentSkillService(StudentSkillRepository repository, CatalogService catalogService,
            ApplicationEventPublisher events) {
        this.repository = repository;
        this.catalogService = catalogService;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<Response> list(Long userId) {
        List<StudentSkill> skills = repository.findByUserId(userId);
        // One batch lookup for all names instead of one query per skill (N+1).
        Map<Long, SkillView> views = catalogService.findSkillsByIds(skills.stream().map(StudentSkill::getSkillId).toList());
        return skills.stream()
                .filter(s -> views.containsKey(s.getSkillId()))
                .map(s -> {
                    SkillView view = views.get(s.getSkillId());
                    return new Response(view.name(), view.category(), s.getProficiency(), s.getSource());
                })
                .sorted(Comparator.comparing(Response::category).thenComparing(Response::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Transactional
    public List<Response> replace(Long userId, List<Entry> entries) {
        Map<String, SkillView> resolved = catalogService.resolveSkills(entries.stream().map(Entry::name).toList());
        Map<Long, Integer> proficiencyBySkill = new LinkedHashMap<>();
        Map<Long, Integer> firstIndexBySkill = new LinkedHashMap<>();
        List<FieldIssue> issues = new ArrayList<>();

        for (int i = 0; i < entries.size(); i++) {
            Entry entry = entries.get(i);
            SkillView skill = resolved.get(SkillNames.normalize(entry.name()));
            String field = "skills[" + i + "].name";
            if (skill == null) {
                issues.add(new FieldIssue(field, "'" + entry.name().trim() + "' is not in the skills list; pick a suggestion"));
            } else if (firstIndexBySkill.containsKey(skill.id())) {
                issues.add(new FieldIssue(field, "is the same skill as skills[" + firstIndexBySkill.get(skill.id())
                        + "] (" + skill.name() + ")"));
            } else {
                firstIndexBySkill.put(skill.id(), i);
                proficiencyBySkill.put(skill.id(), entry.proficiency());
            }
        }
        if (!issues.isEmpty()) {
            throw new Errors.InvalidInput(issues);
        }

        repository.deleteAllForUser(userId);
        repository.saveAll(proficiencyBySkill.entrySet().stream()
                .map(e -> new StudentSkill(userId, e.getKey(), e.getValue(), SkillSource.MANUAL))
                .toList());
        events.publishEvent(new StudentSkillsChanged(userId)); // mandatory-skill rules depend on this list
        return list(userId);
    }
}
