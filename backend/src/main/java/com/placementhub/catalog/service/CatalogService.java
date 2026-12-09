package com.placementhub.catalog.service;

import com.placementhub.catalog.domain.Skill;
import com.placementhub.catalog.domain.SkillAlias;
import com.placementhub.catalog.domain.SkillNames;
import com.placementhub.catalog.dto.BranchResponse;
import com.placementhub.catalog.dto.SkillView;
import com.placementhub.catalog.repository.BranchRepository;
import com.placementhub.catalog.repository.SkillAliasRepository;
import com.placementhub.catalog.repository.SkillRepository;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Public facade of the catalog module: branches and the skills dictionary.
 * Other modules use this class, never the catalog repositories (ArchitectureTest).
 */
@Service
@Transactional(readOnly = true)
public class CatalogService {

    public static final int MAX_SEARCH_RESULTS = 20;

    private final BranchRepository branchRepository;
    private final SkillRepository skillRepository;
    private final SkillAliasRepository skillAliasRepository;

    public CatalogService(BranchRepository branchRepository, SkillRepository skillRepository,
            SkillAliasRepository skillAliasRepository) {
        this.branchRepository = branchRepository;
        this.skillRepository = skillRepository;
        this.skillAliasRepository = skillAliasRepository;
    }

    public List<BranchResponse> listBranches() {
        return branchRepository.findAllByOrderBySortOrderAscNameAsc().stream().map(BranchResponse::from).toList();
    }

    public boolean branchExists(String code) {
        return code != null && branchRepository.existsById(code);
    }

    public String branchName(String code) {
        return branchRepository.findById(code).map(b -> b.getName()).orElse(code);
    }

    /**
     * Resolves free-text skill names (canonical names or aliases, any case) to dictionary skills.
     *
     * @return map from each input's normalized form to its skill; unknown inputs are absent
     */
    public Map<String, SkillView> resolveSkills(Collection<String> names) {
        Set<String> normalized = names.stream().map(SkillNames::normalize).collect(Collectors.toSet());
        if (normalized.isEmpty()) {
            return Map.of();
        }
        Map<String, SkillView> result = new HashMap<>();
        for (Skill skill : skillRepository.findByNormalizedNameIn(normalized)) {
            result.put(skill.getNormalizedName(), SkillView.from(skill));
        }
        Set<String> unresolved = new HashSet<>(normalized);
        unresolved.removeAll(result.keySet());
        if (!unresolved.isEmpty()) {
            List<SkillAlias> aliases = skillAliasRepository.findByAliasNormalizedIn(unresolved);
            Map<Long, Skill> skillsById = skillRepository
                    .findAllById(aliases.stream().map(SkillAlias::getSkillId).toList()).stream()
                    .collect(Collectors.toMap(Skill::getId, Function.identity()));
            for (SkillAlias alias : aliases) {
                Skill skill = skillsById.get(alias.getSkillId());
                if (skill != null) {
                    result.put(alias.getAliasNormalized(), SkillView.from(skill));
                }
            }
        }
        return result;
    }

    /** Batch lookup (one query) so callers never load skills one by one (N+1). */
    public Map<Long, SkillView> findSkillsByIds(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return skillRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Skill::getId, SkillView::from));
    }

    public List<SkillView> searchSkills(String query) {
        String normalized = SkillNames.normalize(query);
        if (normalized == null || normalized.isEmpty()) {
            return List.of();
        }
        String pattern = "%" + escapeLike(normalized) + "%";
        return skillRepository.search(pattern, PageRequest.of(0, MAX_SEARCH_RESULTS)).stream()
                .map(SkillView::from).toList();
    }

    /** Escapes LIKE wildcards so user input is matched literally ('!' is the escape char). */
    static String escapeLike(String value) {
        return value.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }
}
