package com.placementhub.profile.controller;

import com.placementhub.auth.security.AppUserPrincipal;
import com.placementhub.profile.dto.CertificationDto;
import com.placementhub.profile.dto.ProfileRequest;
import com.placementhub.profile.dto.ProfileResponse;
import com.placementhub.profile.service.ProfileService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The signed-in student's own profile. There is no user id in any URL: the "me" resources
 * are always resolved from the session, which makes cross-user access impossible by design.
 */
@RestController
@RequestMapping("/api/v1/me")
public class ProfileController {

    private final ProfileService profileService;

    public ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping("/profile")
    public ProfileResponse getProfile(@AuthenticationPrincipal AppUserPrincipal me) {
        return profileService.get(me.getUserId());
    }

    @PutMapping("/profile")
    public ProfileResponse putProfile(@AuthenticationPrincipal AppUserPrincipal me,
            @Valid @RequestBody ProfileRequest request) {
        return profileService.upsert(me.getUserId(), request);
    }

    @GetMapping("/certifications")
    public List<CertificationDto> getCertifications(@AuthenticationPrincipal AppUserPrincipal me) {
        return profileService.certifications(me.getUserId());
    }

    @PutMapping("/certifications")
    public List<CertificationDto> putCertifications(@AuthenticationPrincipal AppUserPrincipal me,
            @Valid @RequestBody CertificationDto.ListRequest request) {
        return profileService.replaceCertifications(me.getUserId(), request.certifications());
    }
}
