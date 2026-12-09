package com.placementhub.catalog.controller;

import com.placementhub.catalog.dto.BranchResponse;
import com.placementhub.catalog.dto.SkillResponse;
import com.placementhub.catalog.service.CatalogService;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Reference data for forms (branch dropdown, skill autocomplete). Requires sign-in.
 * Parameter constraints use Spring MVC built-in method validation (400 Problem Details);
 * no class-level @Validated, which would raise ConstraintViolationException instead.
 */
@RestController
@RequestMapping("/api/v1")
public class CatalogController {

    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/branches")
    public List<BranchResponse> branches() {
        return catalogService.listBranches();
    }

    @GetMapping("/skills")
    public List<SkillResponse> searchSkills(@RequestParam("q") @Size(min = 1, max = 80) String query) {
        return catalogService.searchSkills(query).stream().map(SkillResponse::from).toList();
    }
}
