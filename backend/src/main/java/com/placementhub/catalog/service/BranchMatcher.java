package com.placementhub.catalog.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Maps the free-text branch list from an email ("CSE/IT/AI & ML", "Computer Science and
 * Engineering, Mechanical") to the branch codes in {@code branches}.
 *
 * <p>Pieces it cannot map are returned as {@code unmatched}, so eligibility can say "not
 * sure" instead of wrongly saying "not eligible". Short codes (IT, EC, ME...) only match in
 * capitals, because "it" or "me" in prose are ordinary words.
 */
public final class BranchMatcher {

    public record Match(boolean allBranches, Set<String> codes, List<String> unmatched) {
    }

    private record Alias(Pattern pattern, String code, int length) {
    }

    private static final Pattern ALL = Pattern.compile(
            "(?i)\\b(?:all|any)\\s+(?:branch(?:es)?|streams?|disciplines?|departments?|engineering\\s+branches)\\b|\\bopen\\s+to\\s+all\\b");
    /** Words that are not branches: degree names, filler and connectors. */
    private static final Set<String> NOISE = Set.of("and", "or", "of", "in", "the", "only", "students", "student",
            "branch", "branches", "stream", "streams", "eligible", "engineering", "eng", "b.tech", "btech", "b.e", "be",
            "b tech", "m.tech", "mtech", "m.e", "degree", "degrees", "all", "from", "with", "for", "dept", "department");
    private static final List<Alias> ALIASES = buildAliases();

    private BranchMatcher() {
    }

    public static Match match(List<String> rawEntries) {
        boolean all = false;
        Set<String> codes = new LinkedHashSet<>();
        List<String> unmatched = new ArrayList<>();
        if (rawEntries == null) {
            return new Match(false, codes, unmatched);
        }
        for (String raw : rawEntries) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            if (ALL.matcher(raw).find()) {
                all = true;
                continue;
            }
            // Longest aliases first, so "Electrical and Electronics" wins over "Electrical".
            StringBuilder rest = new StringBuilder(raw);
            for (Alias alias : ALIASES) {
                Matcher m = alias.pattern().matcher(rest);
                while (m.find()) {
                    codes.add(alias.code());
                    for (int i = m.start(); i < m.end(); i++) {
                        rest.setCharAt(i, ' ');
                    }
                    m = alias.pattern().matcher(rest);
                }
            }
            for (String piece : rest.toString().split("[,;/|&+()\\[\\]\\n]|\\s-\\s|\\band\\b|\\bor\\b")) {
                String p = piece.strip().replaceAll("[.:]+$", "").strip();
                if (p.length() >= 2 && !NOISE.contains(p.toLowerCase(Locale.ROOT)) && p.matches(".*\\p{L}.*")
                        && unmatched.size() < 20 && !unmatched.contains(p)) {
                    unmatched.add(p.length() <= 120 ? p : p.substring(0, 120));
                }
            }
        }
        return new Match(all, codes, unmatched);
    }

    private static List<Alias> buildAliases() {
        Map<String, List<String>> names = new LinkedHashMap<>();
        names.put("CSE", List.of("computer science and engineering", "computer science & engineering", "computer science engineering",
                "computer science", "computer engineering", "comp sci", "comp. sci.", "CSE", "CS", "COE"));
        names.put("IT", List.of("information technology", "IT"));
        names.put("AIML", List.of("artificial intelligence and machine learning", "artificial intelligence & machine learning",
                "AI & ML", "AI&ML", "AI/ML", "AI and ML", "AI-ML", "AIML", "CSE-AIML", "CSE (AIML)", "CSE (AI & ML)"));
        names.put("AIDS", List.of("artificial intelligence and data science", "artificial intelligence & data science",
                "AI & DS", "AI&DS", "AI/DS", "AI and DS", "AI-DS", "AIDS"));
        names.put("DS", List.of("data science", "DS"));
        names.put("CSBS", List.of("computer science and business systems", "computer science & business systems", "CSBS"));
        names.put("CYS", List.of("cyber security", "cybersecurity", "CYS"));
        names.put("IOT", List.of("internet of things", "IoT", "IOT"));
        names.put("ECE", List.of("electronics and communication engineering", "electronics & communication engineering",
                "electronics and communication", "electronics & communication", "electronics and telecommunication",
                "electronics & telecommunication", "ECE", "EC", "ETC", "E&TC", "ENTC", "EXTC"));
        names.put("EEE", List.of("electrical and electronics engineering", "electrical & electronics engineering",
                "electrical and electronics", "electrical & electronics", "EEE"));
        names.put("EE", List.of("electrical engineering", "electrical", "EE"));
        names.put("EIE", List.of("electronics and instrumentation engineering", "electronics and instrumentation",
                "electronics & instrumentation", "EIE", "EI"));
        names.put("ME", List.of("mechanical engineering", "mechanical", "mech", "ME"));
        names.put("MCT", List.of("mechatronics engineering", "mechatronics"));
        names.put("AUTO", List.of("automobile engineering", "automobile", "automotive"));
        names.put("AERO", List.of("aerospace engineering", "aeronautical engineering", "aerospace", "aeronautical", "aero"));
        names.put("CE", List.of("civil engineering", "civil", "CE"));
        names.put("CHE", List.of("chemical engineering", "chemical", "CHE"));
        names.put("BT", List.of("biotechnology", "biotech", "BT"));
        names.put("MCA", List.of("master of computer applications", "MCA"));
        names.put("BCA", List.of("bachelor of computer applications", "BCA"));

        List<Alias> aliases = new ArrayList<>();
        names.forEach((code, list) -> {
            for (String name : list) {
                boolean shortCode = name.equals(name.toUpperCase(Locale.ROOT)) && name.length() <= 6;
                String regex = "(?<![\\p{L}\\p{N}])" + Pattern.quote(name).replace(" ", "\\E\\s+\\Q") + "(?![\\p{L}\\p{N}])";
                aliases.add(new Alias(Pattern.compile(shortCode ? regex : "(?i)" + regex), code, name.length()));
            }
        });
        aliases.sort(Comparator.comparingInt(Alias::length).reversed());
        return List.copyOf(aliases);
    }
}
