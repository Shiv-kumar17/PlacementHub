package com.placementhub.opportunity.service;

import com.placementhub.catalog.dto.BranchResponse;
import com.placementhub.catalog.service.CatalogService;
import com.placementhub.common.error.Errors;
import com.placementhub.common.error.Errors.FieldIssue;
import com.placementhub.common.error.Versions;
import com.placementhub.common.money.Money;
import com.placementhub.common.web.SafeUrls;
import com.placementhub.opportunity.domain.EmploymentType;
import com.placementhub.opportunity.domain.Opportunity;
import com.placementhub.opportunity.domain.OpportunityOverride;
import com.placementhub.opportunity.domain.OpportunityStatus;
import com.placementhub.opportunity.domain.RequiredSkill;
import com.placementhub.opportunity.event.OpportunityRequirementsChanged;
import com.placementhub.opportunity.repository.OpportunityOverrideRepository;
import com.placementhub.opportunity.repository.OpportunityRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Student corrections (docs/PRD.md FR-3.5) as a JSON Merge Patch: a field that is absent stays
 * as it is, {@code null} clears it, any other value replaces it. Only the fields in
 * {@link #EDITABLE} can be changed, each checked with the same ranges as extracted values.
 * Every changed field is recorded in {@code opportunity_field_overrides}, and later emails
 * never overwrite a corrected field. All or nothing: one invalid field saves none.
 */
@Service
public class OpportunityCorrectionService {

    /** Field names as in the API; the order is the order errors are reported in. */
    public static final List<String> EDITABLE = List.of("title", "employmentType", "ctc", "stipendMonthly",
            "registrationDeadline", "registrationUrl", "bondDetails", "status", "minCgpa", "minClass10Pct",
            "minClass12Pct", "maxActiveBacklogs", "maxHistoricalBacklogs", "allBranches", "eligibleBranches",
            "gradYears", "mandatorySkills", "preferredSkills", "extraConditions");

    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
    private static final int MAX_LIST = 30;

    private final OpportunityRepository repository;
    private final OpportunityOverrideRepository overrides;
    private final OpportunityService opportunities;
    private final CatalogService catalog;
    private final ApplicationEventPublisher events;
    private final JsonMapper json;
    private final Clock clock;

    public OpportunityCorrectionService(OpportunityRepository repository, OpportunityOverrideRepository overrides,
            OpportunityService opportunities, CatalogService catalog, ApplicationEventPublisher events, JsonMapper json,
            Clock clock) {
        this.repository = repository;
        this.overrides = overrides;
        this.opportunities = opportunities;
        this.catalog = catalog;
        this.events = events;
        this.json = json;
        this.clock = clock;
    }

    /** One field's change, applied only after every field in the patch has been validated. */
    private record Change(String field, Object oldValue, Object newValue, Consumer<Opportunity> apply) {
    }

    /**
     * @throws Errors.NotFound     for unknown or another student's opportunity
     * @throws Errors.InvalidInput with one issue per bad field (nothing is saved)
     * @throws Errors.Conflict     if {@code version} is stale (saved elsewhere since it was loaded)
     */
    @Transactional
    public void correct(Long userId, String publicId, JsonNode patch) {
        if (patch == null || !patch.isObject()) {
            throw new Errors.InvalidInput("body", "must be a JSON object of fields to change");
        }
        Opportunity o = repository.findByUserIdAndPublicId(userId, publicId)
                .orElseThrow(() -> new Errors.NotFound("No such opportunity."));
        JsonNode version = patch.get("version");
        if (version == null || !version.isIntegralNumber()) {
            throw new Errors.InvalidInput("version", "is required: send the version you loaded, so a newer save isn't overwritten");
        }
        Versions.requireCurrent(o.getVersion(), version.intValue());

        Parser p = new Parser();
        List<Change> changes = new ArrayList<>();
        for (Map.Entry<String, JsonNode> entry : patch.properties()) {
            String field = entry.getKey();
            if (!field.equals("version") && !EDITABLE.contains(field)) {
                p.issue(field, "can't be edited");
            }
        }
        for (String field : EDITABLE) {
            if (patch.has(field)) {
                Change change = parse(field, patch.get(field), o, p);
                if (change != null && !same(change.oldValue(), change.newValue())) {
                    changes.add(change);
                }
            }
        }
        if (!p.issues.isEmpty()) {
            throw new Errors.InvalidInput(p.issues);
        }
        if (changes.isEmpty()) {
            return;
        }
        Instant now = clock.instant();
        for (Change change : changes) {
            change.apply().accept(o);
            overrides.save(new OpportunityOverride(o.getId(), userId, change.field(), json.writeValueAsString(change.oldValue()),
                    json.writeValueAsString(change.newValue()), now));
        }
        repository.saveAndFlush(o); // bumps the version and surfaces a concurrent save as 409
        events.publishEvent(new OpportunityRequirementsChanged(userId, o.getId()));
    }

    private Change parse(String field, JsonNode node, Opportunity o, Parser p) {
        int before = p.issues.size();
        Change change = switch (field) {
            case "title" -> {
                String title = p.text(field, node, 200);
                String role = OpportunityService.normalizeRole(title);
                if (p.issues.size() == before && !role.equals(o.getNormalizedRole()) && repository
                        .findByUserIdAndCompanyIdAndNormalizedRoleAndDriveWindowKey(o.getUserId(), o.getCompanyId(), role,
                                o.getDriveWindowKey()).isPresent()) {
                    p.issue(field, "you already have an opportunity with this company and role");
                }
                yield new Change(field, o.getTitle(), title, x -> x.correctTitle(title, role));
            }
            case "employmentType" -> {
                EmploymentType type = p.enumValue(field, node, EmploymentType.class);
                yield new Change(field, o.getEmploymentType(), type, x -> x.correctEmploymentType(type));
            }
            case "ctc" -> {
                Long paise = p.money(field, node);
                yield new Change(field, o.getCtcPaise(), paise, x -> x.correctCtc(paise));
            }
            case "stipendMonthly" -> {
                Long paise = p.money(field, node);
                yield new Change(field, o.getStipendMonthlyPaise(), paise, x -> x.correctStipend(paise));
            }
            case "registrationDeadline" -> {
                Instant at = p.instant(field, node, clock.instant());
                yield new Change(field, o.getRegistrationDeadline(), at, x -> x.correctDeadline(at));
            }
            case "registrationUrl" -> {
                String url = p.url(field, node);
                yield new Change(field, o.getRegistrationUrl(), url, x -> x.correctRegistrationUrl(url));
            }
            case "bondDetails" -> {
                String bond = p.text(field, node, 500);
                yield new Change(field, o.getBondDetails(), bond, x -> x.correctBondDetails(bond));
            }
            case "status" -> {
                OpportunityStatus status = p.enumValue(field, node, OpportunityStatus.class);
                if (status == null && p.issues.size() == before) {
                    p.issue(field, "can't be empty");
                }
                yield new Change(field, o.getStatus(), status, x -> x.correctStatus(status));
            }
            case "minCgpa" -> {
                BigDecimal v = p.decimal(field, node, BigDecimal.TEN);
                yield new Change(field, o.getMinCgpa(), v, x -> x.correctMinCgpa(v));
            }
            case "minClass10Pct" -> {
                BigDecimal v = p.decimal(field, node, BigDecimal.valueOf(100));
                yield new Change(field, o.getMinClass10Pct(), v, x -> x.correctMinClass10Pct(v));
            }
            case "minClass12Pct" -> {
                BigDecimal v = p.decimal(field, node, BigDecimal.valueOf(100));
                yield new Change(field, o.getMinClass12Pct(), v, x -> x.correctMinClass12Pct(v));
            }
            case "maxActiveBacklogs" -> {
                Integer v = p.integer(field, node, 0, 20);
                yield new Change(field, o.getMaxActiveBacklogs(), v, x -> x.correctMaxActiveBacklogs(v));
            }
            case "maxHistoricalBacklogs" -> {
                Integer v = p.integer(field, node, 0, 20);
                yield new Change(field, o.getMaxHistoricalBacklogs(), v, x -> x.correctMaxHistoricalBacklogs(v));
            }
            case "allBranches" -> {
                if (node.isNull() || !node.isBoolean()) {
                    p.issue(field, "must be true or false");
                    yield null;
                }
                boolean all = node.booleanValue();
                yield new Change(field, o.isAllBranches(), all, x -> x.correctAllBranches(all));
            }
            case "eligibleBranches" -> {
                Set<String> codes = p.branches(field, node);
                List<String> old = o.getEligibleBranches().stream().sorted().toList();
                List<String> sorted = codes.stream().sorted().toList();
                boolean unmatchedLeft = !o.getUnmatchedBranches().isEmpty();
                // Settling unmatched names counts as a change even if the codes stay the same.
                yield new Change(field, unmatchedLeft ? null : old, sorted, x -> x.correctBranches(codes));
            }
            case "gradYears" -> {
                List<Integer> years = p.years(field, node, clock.instant());
                List<Integer> old = o.getGradYears().stream().map(Short::intValue).sorted().toList();
                yield new Change(field, old, years, x -> x.correctGradYears(years));
            }
            case "mandatorySkills", "preferredSkills" -> {
                List<String> names = p.textList(field, node, 80);
                RequiredSkill.Requirement kind = field.equals("mandatorySkills")
                        ? RequiredSkill.Requirement.MANDATORY : RequiredSkill.Requirement.PREFERRED;
                List<String> old = o.getSkills().stream().filter(s -> s.getRequirement() == kind)
                        .map(RequiredSkill::getRawName).toList();
                yield new Change(field, old, names, x -> {
                    List<String> other = x.getSkills().stream().filter(s -> s.getRequirement() != kind)
                            .map(RequiredSkill::getRawName).toList();
                    x.setSkills(kind == RequiredSkill.Requirement.MANDATORY
                            ? opportunities.buildSkills(names, other) : opportunities.buildSkills(other, names));
                });
            }
            case "extraConditions" -> {
                String text = p.text(field, node, 1000);
                yield new Change(field, o.getExtraConditions(), text, x -> x.correctExtraConditions(text));
            }
            default -> throw new IllegalStateException("unhandled editable field " + field);
        };
        return p.issues.size() == before ? change : null;
    }

    private static boolean same(Object a, Object b) {
        if (a instanceof BigDecimal x && b instanceof BigDecimal y) {
            return x.compareTo(y) == 0;
        }
        return Objects.equals(a, b);
    }

    /** Per-field parsing; problems are collected so the student sees all of them at once. */
    private final class Parser {
        private final List<FieldIssue> issues = new ArrayList<>();
        private Set<String> knownBranches;

        void issue(String field, String message) {
            issues.add(new FieldIssue(field, message));
        }

        String text(String field, JsonNode node, int max) {
            if (node.isNull()) {
                return null;
            }
            if (!node.isString()) {
                issue(field, "must be text");
                return null;
            }
            String value = node.asString().strip().replaceAll("\\s+", " ");
            if (value.length() > max) {
                issue(field, "must be at most " + max + " characters");
                return null;
            }
            return value.isEmpty() ? null : value;
        }

        <E extends Enum<E>> E enumValue(String field, JsonNode node, Class<E> type) {
            if (node.isNull()) {
                return null;
            }
            try {
                return Enum.valueOf(type, node.asString().strip().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                issue(field, "is not a valid value");
                return null;
            }
        }

        BigDecimal decimal(String field, JsonNode node, BigDecimal max) {
            if (node.isNull()) {
                return null;
            }
            if (!node.isNumber()) {
                issue(field, "must be a number");
                return null;
            }
            BigDecimal value = node.decimalValue();
            if (value.signum() < 0 || value.compareTo(max) > 0 || value.stripTrailingZeros().scale() > 2) {
                issue(field, "must be between 0 and " + max.toPlainString() + " with at most 2 decimals");
                return null;
            }
            return value.setScale(2);
        }

        Integer integer(String field, JsonNode node, int min, int max) {
            if (node.isNull()) {
                return null;
            }
            if (!node.isIntegralNumber() || node.intValue() < min || node.intValue() > max) {
                issue(field, "must be a whole number from " + min + " to " + max);
                return null;
            }
            return node.intValue();
        }

        Long money(String field, JsonNode node) {
            if (node.isNull()) {
                return null;
            }
            JsonNode amount = node.get("amountPaise");
            JsonNode currency = node.get("currency");
            if (!node.isObject() || amount == null || !amount.isIntegralNumber()) {
                issue(field, "must be { amountPaise, currency }");
                return null;
            }
            if (currency != null && !currency.isNull() && !"INR".equals(currency.asString())) {
                issue(field, "only INR is supported");
                return null;
            }
            long paise = amount.longValue();
            if (paise <= 0 || paise > Money.MAX_PAISE) {
                issue(field, "must be more than 0 and at most ₹10 crore");
                return null;
            }
            return paise;
        }

        Instant instant(String field, JsonNode node, Instant now) {
            if (node.isNull()) {
                return null;
            }
            try {
                Instant at = OffsetDateTime.parse(node.asString()).toInstant();
                if (at.isBefore(now.minus(Duration.ofDays(400))) || at.isAfter(now.plus(Duration.ofDays(730)))) {
                    issue(field, "is not a plausible date");
                    return null;
                }
                return at;
            } catch (DateTimeParseException e) {
                issue(field, "must be a date and time with a zone, e.g. 2026-12-15T18:00:00+05:30");
                return null;
            }
        }

        String url(String field, JsonNode node) {
            if (node.isNull()) {
                return null;
            }
            String url = node.isString() ? SafeUrls.httpOrNull(node.asString()) : null;
            if (url == null) {
                issue(field, "must be an http or https link");
            }
            return url;
        }

        Set<String> branches(String field, JsonNode node) {
            if (node.isNull()) {
                return Set.of();
            }
            if (knownBranches == null) {
                knownBranches = catalog.listBranches().stream().map(BranchResponse::code).collect(Collectors.toSet());
            }
            Set<String> codes = new LinkedHashSet<>();
            for (String raw : textList(field, node, 16)) {
                String code = raw.toUpperCase(Locale.ROOT);
                if (!knownBranches.contains(code)) {
                    issue(field, "'" + raw + "' is not a known branch code");
                } else {
                    codes.add(code);
                }
            }
            return codes;
        }

        List<Integer> years(String field, JsonNode node, Instant now) {
            if (node.isNull()) {
                return List.of();
            }
            int thisYear = now.atZone(INDIA).getYear();
            List<Integer> years = new ArrayList<>();
            if (!node.isArray() || node.size() > 10) {
                issue(field, "must be a list of up to 10 years");
                return years;
            }
            for (JsonNode y : node) {
                if (!y.isIntegralNumber() || y.intValue() < thisYear - 1 || y.intValue() > thisYear + 6) {
                    issue(field, "years must be between " + (thisYear - 1) + " and " + (thisYear + 6));
                    return years;
                }
                if (!years.contains(y.intValue())) {
                    years.add(y.intValue());
                }
            }
            years.sort(null);
            return years;
        }

        List<String> textList(String field, JsonNode node, int max) {
            if (node.isNull()) {
                return List.of();
            }
            if (!node.isArray() || node.size() > MAX_LIST) {
                issue(field, "must be a list of up to " + MAX_LIST + " items");
                return List.of();
            }
            Map<String, String> unique = new LinkedHashMap<>();
            for (JsonNode item : node) {
                if (!item.isString() || item.asString().isBlank() || item.asString().strip().length() > max) {
                    issue(field, "each item must be text of 1 to " + max + " characters");
                    return List.of();
                }
                String value = item.asString().strip().replaceAll("\\s+", " ");
                unique.putIfAbsent(value.toLowerCase(Locale.ROOT), value);
            }
            return List.copyOf(unique.values());
        }
    }
}
