package com.placementhub.company.service;

import com.placementhub.company.domain.Company;
import com.placementhub.company.dto.CompanyView;
import com.placementhub.company.repository.CompanyRepository;
import java.text.Normalizer;
import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The company module's facade. */
@Service
public class CompanyService {

    private final CompanyRepository repository;

    public CompanyService(CompanyRepository repository) {
        this.repository = repository;
    }

    /**
     * The company with this name, created on first sight. Names are matched after
     * normalization ("Nimbus Analytics Pvt. Ltd." = "nimbus analytics").
     *
     * <p>Known limit: two first-ever mentions of the same new company saved at the same instant
     * can race on the unique key; one request then fails and can simply be retried.
     */
    @Transactional
    public CompanyView findOrCreate(String name, String website, boolean demo) {
        String normalized = normalize(name);
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("company name is blank after normalization");
        }
        Company company = repository.findByNormalizedName(normalized)
                .orElseGet(() -> repository.save(Company.named(name.strip(), normalized, website, demo)));
        company.learnWebsite(website);
        return CompanyView.from(company);
    }

    @Transactional(readOnly = true)
    public Map<Long, CompanyView> findByIds(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return repository.findAllById(ids).stream().map(CompanyView::from)
                .collect(Collectors.toMap(CompanyView::id, Function.identity()));
    }

    /**
     * The same normalization for free text (an email), without dropping suffixes or truncating,
     * so a normalized company name can be searched for in it as whole words.
     */
    public static String normalizeText(String text) {
        if (text == null) {
            return "";
        }
        return Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)
                .replace("&", " and ")
                .replaceAll("[^\\p{L}\\p{N} ]", " ")
                .replaceAll("\\s+", " ")
                .strip();
    }

    /** Lower-case, "&" as "and", punctuation and legal suffixes (Pvt, Ltd, Inc, LLP...) removed. */
    public static String normalize(String name) {
        if (name == null) {
            return "";
        }
        String n = normalizeText(name);
        String previous;
        do {
            previous = n;
            n = n.replaceAll("\\s+(?:pvt|private|ltd|limited|llp|inc|incorporated|corp|corporation|plc|gmbh|co)$", "").strip();
        } while (!n.equals(previous));
        return n.length() <= 200 ? n : n.substring(0, 200);
    }
}
