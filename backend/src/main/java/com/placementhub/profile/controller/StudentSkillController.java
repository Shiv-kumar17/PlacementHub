package com.placementhub.profile.controller;

import com.placementhub.auth.security.AppUserPrincipal;
import com.placementhub.profile.dto.StudentSkillDtos;
import com.placementhub.profile.service.StudentSkillService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me/skills")
public class StudentSkillController {

    private final StudentSkillService skillService;

    public StudentSkillController(StudentSkillService skillService) {
        this.skillService = skillService;
    }

    @GetMapping
    public List<StudentSkillDtos.Response> list(@AuthenticationPrincipal AppUserPrincipal me) {
        return skillService.list(me.getUserId());
    }

    @PutMapping
    public List<StudentSkillDtos.Response> replace(@AuthenticationPrincipal AppUserPrincipal me,
            @Valid @RequestBody StudentSkillDtos.UpdateRequest request) {
        return skillService.replace(me.getUserId(), request.skills());
    }
}
