package com.placementhub.profile.service;

import com.placementhub.catalog.domain.CompanyCategory;
import com.placementhub.common.error.Errors;
import com.placementhub.common.error.Versions;
import com.placementhub.common.money.Money;
import com.placementhub.profile.domain.CareerFactor;
import com.placementhub.profile.domain.CareerWeights;
import com.placementhub.profile.domain.StudentPreferences;
import com.placementhub.profile.dto.PreferencesDtos.CareerWeightsRequest;
import com.placementhub.profile.dto.PreferencesDtos.CareerWeightsResponse;
import com.placementhub.profile.dto.PreferencesDtos.PreferencesRequest;
import com.placementhub.profile.dto.PreferencesDtos.PreferencesResponse;
import com.placementhub.profile.repository.CareerWeightsRepository;
import com.placementhub.profile.repository.StudentPreferencesRepository;
import java.util.Collection;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Job preferences and Career Fit weights. Both are optional: sensible defaults apply until saved. */
@Service
public class PreferencesService {

    private final StudentPreferencesRepository preferencesRepository;
    private final CareerWeightsRepository weightsRepository;

    public PreferencesService(StudentPreferencesRepository preferencesRepository,
            CareerWeightsRepository weightsRepository) {
        this.preferencesRepository = preferencesRepository;
        this.weightsRepository = weightsRepository;
    }

    @Transactional(readOnly = true)
    public PreferencesResponse getPreferences(Long userId) {
        return preferencesRepository.findWithListsByUserId(userId)
                .map(PreferencesService::toResponse)
                .orElse(new PreferencesResponse(List.of(), List.of(), null, null, null));
    }

    @Transactional
    public PreferencesResponse updatePreferences(Long userId, PreferencesRequest request) {
        StudentPreferences preferences = preferencesRepository.findWithListsByUserId(userId)
                .orElseGet(() -> StudentPreferences.newFor(userId));
        Versions.requireCurrent(preferences.getVersion(), request.version());
        preferences.update(
                cleanList(request.preferredRoles()),
                cleanList(request.preferredLocations()),
                request.expectedCtc() == null ? null : request.expectedCtc().amountPaise(),
                ProfileService.blankToNull(request.careerGoals()));
        return toResponse(preferencesRepository.saveAndFlush(preferences));
    }

    @Transactional(readOnly = true)
    public CareerWeightsResponse getWeights(Long userId) {
        return weightsRepository.findWithCompanyTypesByUserId(userId)
                .map(w -> toResponse(w.asMap(), w.getPreferredCompanyTypes(), true, w.getVersion()))
                .orElseGet(PreferencesService::defaultWeights);
    }

    @Transactional
    public CareerWeightsResponse updateWeights(Long userId, CareerWeightsRequest request) {
        Map<CareerFactor, Integer> weights = toMap(request);
        if (weights.values().stream().mapToInt(Integer::intValue).sum() == 0) {
            // FR-9.3: Career Fit = sum(score x weight) / sum(weight); all zeros would divide by zero.
            throw new Errors.BusinessRuleViolation(
                    "At least one factor needs a weight above 0, otherwise there is nothing to rank opportunities by.");
        }
        CareerWeights entity = weightsRepository.findWithCompanyTypesByUserId(userId)
                .orElseGet(() -> CareerWeights.newFor(userId));
        Versions.requireCurrent(entity.getVersion(), request.version());
        Set<CompanyCategory> companyTypes = request.preferredCompanyTypes() == null
                ? Set.of() : request.preferredCompanyTypes();
        entity.update(weights, companyTypes);
        entity = weightsRepository.saveAndFlush(entity);
        return toResponse(entity.asMap(), entity.getPreferredCompanyTypes(), true, entity.getVersion());
    }

    /**
     * Trims, collapses spaces, drops blanks and removes case-insensitive duplicates
     * ("Bengaluru" and "bengaluru " are the same city), keeping the first spelling.
     */
    static List<String> cleanList(Collection<String> values) {
        if (values == null) {
            return List.of();
        }
        Map<String, String> byKey = new LinkedHashMap<>();
        for (String value : values) {
            if (value == null) {
                continue;
            }
            String cleaned = value.trim().replaceAll("\\s+", " ");
            if (!cleaned.isEmpty()) {
                byKey.putIfAbsent(cleaned.toLowerCase(Locale.ROOT), cleaned);
            }
        }
        return List.copyOf(byKey.values());
    }

    private static PreferencesResponse toResponse(StudentPreferences p) {
        return new PreferencesResponse(sorted(p.getPreferredRoles()), sorted(p.getPreferredLocations()),
                p.getExpectedCtcPaise() == null ? null : Money.inr(p.getExpectedCtcPaise()),
                p.getCareerGoals(), p.getVersion());
    }

    private static List<String> sorted(Collection<String> values) {
        return values.stream().sorted(String.CASE_INSENSITIVE_ORDER).toList();
    }

    private static CareerWeightsResponse defaultWeights() {
        Map<CareerFactor, Integer> defaults = new EnumMap<>(CareerFactor.class);
        for (CareerFactor factor : CareerFactor.values()) {
            defaults.put(factor, CareerFactor.DEFAULT_WEIGHT);
        }
        return toResponse(defaults, EnumSet.noneOf(CompanyCategory.class), false, null);
    }

    private static Map<CareerFactor, Integer> toMap(CareerWeightsRequest r) {
        Map<CareerFactor, Integer> map = new EnumMap<>(CareerFactor.class);
        map.put(CareerFactor.SALARY, r.salary());
        map.put(CareerFactor.CAREER_GROWTH, r.careerGrowth());
        map.put(CareerFactor.LEARNING, r.learning());
        map.put(CareerFactor.WORK_LIFE_BALANCE, r.workLifeBalance());
        map.put(CareerFactor.JOB_SECURITY, r.jobSecurity());
        map.put(CareerFactor.COMPANY_TYPE, r.companyType());
        map.put(CareerFactor.JOB_ROLE, r.jobRole());
        map.put(CareerFactor.LOCATION, r.location());
        map.put(CareerFactor.TECH_STACK, r.techStack());
        map.put(CareerFactor.EMPLOYMENT_CONDITIONS, r.employmentConditions());
        return map;
    }

    private static CareerWeightsResponse toResponse(Map<CareerFactor, Integer> w, Set<CompanyCategory> companyTypes,
            boolean customized, Integer version) {
        return new CareerWeightsResponse(w.get(CareerFactor.SALARY), w.get(CareerFactor.CAREER_GROWTH),
                w.get(CareerFactor.LEARNING), w.get(CareerFactor.WORK_LIFE_BALANCE), w.get(CareerFactor.JOB_SECURITY),
                w.get(CareerFactor.COMPANY_TYPE), w.get(CareerFactor.JOB_ROLE), w.get(CareerFactor.LOCATION),
                w.get(CareerFactor.TECH_STACK), w.get(CareerFactor.EMPLOYMENT_CONDITIONS),
                companyTypes, customized, version);
    }
}
