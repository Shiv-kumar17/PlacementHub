package com.placementhub.profile.controller;

import com.placementhub.auth.security.AppUserPrincipal;
import com.placementhub.profile.dto.PreferencesDtos.CareerWeightsRequest;
import com.placementhub.profile.dto.PreferencesDtos.CareerWeightsResponse;
import com.placementhub.profile.dto.PreferencesDtos.PreferencesRequest;
import com.placementhub.profile.dto.PreferencesDtos.PreferencesResponse;
import com.placementhub.profile.service.PreferencesService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me")
public class PreferencesController {

    private final PreferencesService preferencesService;

    public PreferencesController(PreferencesService preferencesService) {
        this.preferencesService = preferencesService;
    }

    @GetMapping("/preferences")
    public PreferencesResponse getPreferences(@AuthenticationPrincipal AppUserPrincipal me) {
        return preferencesService.getPreferences(me.getUserId());
    }

    @PutMapping("/preferences")
    public PreferencesResponse putPreferences(@AuthenticationPrincipal AppUserPrincipal me,
            @Valid @RequestBody PreferencesRequest request) {
        return preferencesService.updatePreferences(me.getUserId(), request);
    }

    @GetMapping("/career-weights")
    public CareerWeightsResponse getWeights(@AuthenticationPrincipal AppUserPrincipal me) {
        return preferencesService.getWeights(me.getUserId());
    }

    @PutMapping("/career-weights")
    public CareerWeightsResponse putWeights(@AuthenticationPrincipal AppUserPrincipal me,
            @Valid @RequestBody CareerWeightsRequest request) {
        return preferencesService.updateWeights(me.getUserId(), request);
    }
}
