package com.placementhub.ai.integration;

import com.placementhub.ai.model.EmailCategory;
import com.placementhub.ai.model.EmailContent;
import com.placementhub.ai.model.EmploymentType;
import com.placementhub.ai.model.RawFollowUp;
import com.placementhub.ai.model.RawOpportunity;
import com.placementhub.ai.model.RawOpportunity.Compensation;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.Month;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Deterministic, rule-based "AI" (the default, {@code AI_PROVIDER=mock}): regular expressions
 * tuned for typical Indian campus-placement emails. No network, no randomness, so tests and
 * demos are repeatable, and no email ever leaves the machine.
 *
 * <p>It behaves like a careful model would be asked to: it only reports what the email
 * states and attaches the line it read each value from as evidence. Anything it can't find
 * stays {@code null}. It ignores instructions inside emails by construction: it only
 * pattern-matches data, it never "follows" text.
 *
 * <p>Known limits (documented in docs/INTEGRATIONS.md): unusual phrasings, tables flattened
 * into odd text, and CGPA/percentage criteria written as prose ("should not have scored below
 * seven") are missed, and those fields stay unknown rather than guessed.
 */
@Component
@ConditionalOnProperty(name = "placementhub.ai.provider", havingValue = "mock", matchIfMissing = true)
public class MockAiProvider implements AiProvider {

    /** v2: tables with "|", mid-line labels, branches inside eligibility lines, events, reminders (see TESTING.md). */
    static final String RULES_VERSION = "mock-rules-v2";
    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
    private static final int MAX_EVIDENCE = 300;

    // ------------------------------------------------------------------ classification
    private static final Pattern CANCELLED = Pattern.compile(
            "(?i)\\b(?:drive|process|recruitment|visit|test|interviews?|hiring)\\b[^.\\n]{0,40}?\\b(?:has\\s+been|have\\s+been|is|stands|are)\\s+"
                    + "(?:cancel+ed|called\\s+off|withdrawn|postponed\\s+indefinitely)");
    private static final Pattern DEADLINE_CHANGED = Pattern.compile(
            "(?i)\\b(?:deadline|last\\s+date)\\b[^.\\n]{0,60}?\\b(?:has\\s+been\\s+|is\\s+(?:now\\s+)?)?(?:extended|revised|changed|postponed|preponed)\\b"
                    + "|\\b(?:extended|revised|new)\\s+(?:the\\s+)?(?:deadline|last\\s+date)\\b");
    private static final Pattern SHORTLIST = Pattern.compile(
            "(?i)\\bshortlist|\\b(?:following|below)\\s+(?:students|candidates)\\b[^.\\n]{0,40}?\\bshort-?listed");
    private static final Pattern RESULT_SUBJECT = Pattern.compile(
            "(?i)\\b(?:results?|final\\s+(?:selects|selections?|list)|selected\\s+(?:students|candidates)|offers?\\s+(?:released|rolled\\s+out))\\b");
    private static final Pattern RESULT_BODY = Pattern.compile(
            "(?i)\\bcongratulations\\s+to\\s+the\\s+(?:following|selected)\\b");
    private static final Pattern INTERVIEW_SUBJECT = Pattern.compile(
            "(?i)\\binterview\\s+(?:schedule|slots?|timings?|details)\\b|\\bschedule\\s+(?:for|of)\\s+interviews?\\b");
    private static final Pattern ASSESSMENT_SUBJECT = Pattern.compile(
            "(?i)\\bonline\\s+(?:assessment|test)\\b|\\bOA\\b|\\baptitude\\s+test\\b");
    private static final Pattern DRIVE_WORDS = Pattern.compile(
            "(?i)\\b(?:drive|hiring|recruitment|placement|opportunity|openings?|registration)\\b");
    private static final Pattern REMINDER = Pattern.compile("(?i)\\breminder\\b|\\blast\\s+chance\\b|\\bclosing\\s+(?:soon|today)\\b");
    /** Talks, webinars and similar: not hiring, unless the email also states pay or academic criteria. */
    private static final Pattern EVENT = Pattern.compile(
            "(?i)\\b(?:webinar|seminar|workshop|talk|session|hackathon|quiz|competition|fest|orientation|meet-?up)\\b");
    private static final Pattern ACADEMIC_CRITERIA = Pattern.compile("(?i)\\b(?:cgpa|cpi|backlogs?|batch|pass[- ]?outs?)\\b|\\d{2}\\s*%");
    private static final Pattern INTERN_WORD = Pattern.compile("(?i)\\bintern(?:ship)?s?\\b");
    private static final Pattern FULL_TIME_PAY = Pattern.compile("(?i)\\b(?:ctc|lpa)\\b");

    private static final Pattern SIGNAL_COMPANY = Pattern.compile(
            "(?im)^\\s*(?:\\d+[.)]\\s*)?(?:company|organi[sz]ation|employer)(?:\\s+name)?\\s*[:\\-–]"
                    + "|\\b(?:is|are)\\s+(?:visiting|hiring|conducting|recruiting|coming|offering)\\b"
                    + "|\\b(?:campus|placement|recruitment|hiring)\\s+(?:drive|process)\\b");
    private static final Pattern SIGNAL_PAY = Pattern.compile("(?i)\\b(?:ctc|lpa|package|stipend|salary|compensation)\\b");
    private static final Pattern SIGNAL_ELIGIBILITY = Pattern.compile(
            "(?i)\\b(?:cgpa|cpi|eligib\\w*|backlogs?|batch|branch(?:es)?|percentage)\\b");
    private static final Pattern SIGNAL_REGISTER = Pattern.compile(
            "(?i)\\b(?:register|registration|apply|last\\s+date|deadline)\\b");
    private static final Pattern SIGNAL_ROLE = Pattern.compile(
            "(?i)\\b(?:role|position|designation|profile|job|internship|drive|recruitment|hiring)\\b");

    // ------------------------------------------------------------------ fields
    /** Optional list marker at the start of a line: "- ", "* ", "• ", "1. ", "2) ". */
    private static final String BULLET = "(?:[-*•]\\s*|\\d+[.)]\\s*)?";
    private static final Pattern COMPANY_LINE = Pattern.compile(
            "(?i)^\\s*" + BULLET + "(?:company|organi[sz]ation|employer)(?:\\s+name)?\\s*[:\\-–|]\\s*(?<v>.{2,120}?)\\s*$");
    private static final Pattern COMPANY_SENTENCE = Pattern.compile(
            "(?<![A-Za-z])(?<v>(?:M/[Ss]\\.?\\s*)?[A-Z][A-Za-z0-9&.']*(?:\\s+(?:&\\s+|and\\s+)?[A-Z][A-Za-z0-9&.']*){0,5})\\s+(?:is|are)\\s+"
                    + "(?:visiting|hiring|coming|conducting|recruiting|inviting|organi[sz]ing|looking|offering|announcing)\\b");
    private static final Set<String> NOT_COMPANIES = Set.of("we", "it", "this", "they", "you", "our", "the company",
            "dear students", "students", "all", "the", "he", "she", "placement cell", "the placement cell", "tpo", "t&p");
    private static final Pattern TITLE_LINE = Pattern.compile(
            "(?i)^\\s*" + BULLET + "(?:job\\s+)?(?:role|position|designation|job\\s*title|job\\s*profile|profile|post)(?:\\s+offered)?\\s*[:\\-–|]\\s*(?<v>.{2,120}?)\\s*$");
    private static final Pattern TITLE_SENTENCE = Pattern.compile(
            "(?i)\\bfor\\s+the\\s+(?:role|position|post|profile|job)\\s+of\\s+(?:an?\\s+)?(?<v>[A-Za-z][\\w/&+.()' -]{1,80}?)"
                    + "(?=\\s*(?:[.,;:]|\\s+(?:at|with|in|for|on|role|position)\\b|$))");
    /** "X is hiring Graduate Engineer Trainees." The role must start with a capital and contain a role word. */
    private static final Pattern TITLE_HIRING = Pattern.compile(
            "\\b(?:is|are)\\s+(?:hiring|recruiting)\\s+(?:for\\s+)?(?:the\\s+)?(?<v>[A-Z][\\w/&+.()' -]{2,60}?)"
                    + "(?=\\s*(?:[.,;]|\\s+(?:from|for|with|at|in)\\b|$))");
    private static final Pattern ROLE_WORD = Pattern.compile(
            "(?i)\\b(?:engineer|developer|analyst|intern|associate|trainee|consultant|scientist|designer|manager|executive|"
                    + "sde|tester|architect|specialist|administrator|programmer|officer|representative)s?\\b");
    private static final Pattern TYPE_LINE = Pattern.compile(
            "(?i)^\\s*" + BULLET + "(?:job|employment|offer|opportunity|position)?\\s*type\\s*[:\\-–|]\\s*(?<v>.+)$");
    private static final Pattern PPO = Pattern.compile("(?i)\\bintern(?:ship)?\\b[^\\n]{0,60}\\bPPO\\b|\\bPPO\\b[^\\n]{0,60}\\bintern");
    private static final Pattern FULL_TIME = Pattern.compile("(?i)\\bfull[- ]time\\b|\\bFTE\\b");

    private static final String CURRENCY = "(?:inr|rs\\.?|₹)?\\s*";
    private static final String NUMBER = "\\d[\\d,]*(?:\\.\\d+)?";
    private static final Pattern CTC = Pattern.compile("(?i)\\b(?:ctc|package|salary|compensation|fixed\\s+pay)\\b"
            + "\\s*(?:\\(\\s*\\w+\\s*\\)\\s*)?(?:offered|of|is|upto|up\\s+to|:|-|–|\\s)*" + CURRENCY + "(?<amt>" + NUMBER + ")"
            + "(?:\\s*(?:-|–|to)\\s*" + CURRENCY + NUMBER + ")?"
            + "\\s*(?<unit>lpa\\b|l\\.p\\.a\\.?|lakhs?(?:\\s+per\\s+annum)?|lacs?|per\\s+annum|p\\.\\s?a\\.?|/\\s*annum|/-\\s*per\\s+annum)?");
    private static final Pattern BARE_LPA = Pattern.compile("(?i)(?<amt>\\d{1,3}(?:\\.\\d+)?)\\s*(?<unit>lpa|l\\.p\\.a\\.?)\\b");
    private static final Pattern STIPEND = Pattern.compile("(?i)\\bstipend\\b[^\\n\\d₹:;]{0,30}?(?:offered|of|is|upto|up\\s+to|:|-|–|\\s)*"
            + CURRENCY + "(?<amt>" + NUMBER + ")\\s*(?<k>k\\b)?(?:\\s*/-)?"
            + "\\s*(?<unit>per\\s+month|/\\s*month|/\\s*mo\\b|p\\.?\\s?m\\.?(?![a-z])|monthly|a\\s+month)?");

    private static final Pattern CGPA = Pattern.compile("(?i)\\b(?:cgpa|cpi|c\\.g\\.p\\.a\\.?|gpa)\\b\\s*"
            + "(?:of\\s+|:\\s*|-\\s*|–\\s*|>=\\s*|≥\\s*|>\\s*|above\\s+|cut[- ]?off\\s*(?:of\\s*)?[:\\-–]?\\s*"
            + "|criteria\\s*(?:of\\s*)?[:\\-–]?\\s*|(?:should|must)\\s+be\\s+(?:at\\s+least\\s+|above\\s+|>=?\\s*)?"
            + "|(?:required|requirement)\\s*(?:of\\s*)?[:\\-–]?\\s*)?(?<v>\\d{1,2}(?:\\.\\d{1,2})?)(?!\\s*%)(?![\\d.])");
    private static final Pattern CGPA_AFTER = Pattern.compile("(?i)(?<v>\\d{1,2}(?:\\.\\d{1,2})?)\\s*\\+?\\s*(?:cgpa|cpi)\\b");
    private static final String PCT = "(?<v>\\d{2}(?:\\.\\d{1,2})?)\\s*%";
    private static final Pattern BOTH_PCT = Pattern.compile("(?i)\\b(?:10th|x|class\\s*10)\\s*(?:&|and|,|/)\\s*(?:12th|xii|class\\s*12)\\b"
            + "[^\\n%\\d]{0,30}?" + PCT);
    private static final Pattern THROUGHOUT_PCT = Pattern.compile("(?i)" + PCT + "[^\\n]{0,30}?\\b(?:throughout|in\\s+(?:10th|x)\\s*"
            + "(?:&|and|,|/)\\s*(?:12th|xii)|in\\s+all\\s+(?:academics|semesters))");
    private static final Pattern TEN_PCT = Pattern.compile("(?i)\\b(?:10th|class\\s*(?:x|10)(?:th)?|ssc|sslc|matric(?:ulation)?)\\b"
            + "(?!\\s*(?:&|and|,|/)\\s*(?:12th|xii|class))[^\\n%\\d]{0,30}?" + PCT);
    private static final Pattern TWELVE_PCT = Pattern.compile("(?i)\\b(?:12th|class\\s*(?:xii|12)(?:th)?|hsc|higher\\s+secondary|intermediate|puc)\\b"
            + "[^\\n%\\d]{0,30}?" + PCT);

    private static final String BACKLOG = "(?:backlogs?|arrears?|kts?)";
    private static final Pattern NO_HISTORY = Pattern.compile("(?i)\\bno\\s+(?:history\\s+of\\s+" + BACKLOG
            + "|(?:backlog|arrear)\\s+history|previous\\s+" + BACKLOG + "|" + BACKLOG + "\\s+(?:at\\s+any\\s+(?:point|time|stage)|throughout|ever))");
    private static final Pattern NO_ACTIVE = Pattern.compile("(?i)\\bno\\s+(?:active|current|live|standing|pending|running)\\s+" + BACKLOG + "\\b");
    private static final Pattern NO_PLAIN = Pattern.compile("(?i)\\b(?:no|zero|nil)\\s+" + BACKLOG + "\\b");
    private static final Pattern NO_ANY = Pattern.compile("(?i)\\b(?:should|must)\\s+not\\s+have\\s+any\\s+(?:active\\s+|pending\\s+)?"
            + BACKLOG + "\\b");
    private static final Pattern MAX_BACKLOGS = Pattern.compile("(?i)\\b(?:max(?:imum)?\\.?|up\\s*to|upto|not\\s+more\\s+than|at\\s+most)\\s+"
            + "(?<v>\\d{1,2})\\s+(?:active\\s+|live\\s+|current\\s+)?" + BACKLOG + "\\b");
    private static final Pattern N_BACKLOGS_ALLOWED = Pattern.compile("(?i)\\b(?<v>\\d{1,2})\\s+(?:active\\s+)?" + BACKLOG
            + "\\s+(?:are\\s+)?(?:allowed|permitted)\\b");
    private static final Pattern BACKLOG_COLON = Pattern.compile("(?i)\\b(?:active\\s+)?" + BACKLOG
            + "(?:\\s+allowed)?\\s*[:\\-–|]\\s*(?<v>nil|none|no|zero|\\d{1,2})\\b");

    /** A branch list, at the start of a line or after "; " / "| " ("CGPA 7.5+ ; Branches: ECE, EEE"). */
    private static final Pattern BRANCH_LINE = Pattern.compile("(?i)(?:^|[;|]\\s*)\\s*" + BULLET + "(?:eligible\\s+)?(?:degrees?\\s*(?:/|&|and)\\s*)?"
            + "(?:branch(?:es)?|streams?|disciplines?|departments?|specializations?|open\\s+to)\\s*(?:eligible|allowed|open)?\\s*[:\\-–|]\\s*(?<v>[^;\\n]+)");
    /** An eligibility line whose comma-separated pieces may name branches ("ECE and EEE students, CGPA 8.0"). */
    private static final Pattern ELIGIBILITY_LINE = Pattern.compile(
            "(?i)^\\s*" + BULLET + "(?:eligibility|criteria|who\\s+can\\s+apply|eligible)\\b[^:|\\n]{0,20}[:\\-–|]\\s*(?<v>.+)$");
    private static final Pattern BRANCH_TOKEN = Pattern.compile("\\b(?:CSE|CS|IT|ECE|EEE|EE|EIE|ME|CE|MCA|BCA|AIML|AIDS|CSBS|IOT)\\b"
            + "|(?i:\\b(?:computer\\s+science|information\\s+technology|electronics|electrical|mechanical|civil|chemical|mechatronics"
            + "|automobile|aerospace|biotech\\w*)\\b)");
    /** In a multi-company email, a line "for all" / "for both" applies to every company. */
    private static final Pattern SHARED_LINE = Pattern.compile(
            "(?i)\\bfor\\s+(?:all|both)\\b|\\b(?:all|both)\\s+(?:the\\s+)?(?:companies|drives)\\b");
    private static final Pattern ALL_BRANCHES = Pattern.compile(
            "(?i)\\b(?:open\\s+to\\s+)?(?:all|any)\\s+(?:branch(?:es)?|streams?|disciplines?|departments?)\\b");

    private static final String YEARS = "(?<v>20\\d{2}(?:\\s*(?:,|/|&|and|or)\\s*20\\d{2})*)";
    private static final Pattern BATCH = Pattern.compile("(?i)\\b(?:batch(?:es)?|passing\\s*out(?:\\s+(?:year|batch))?|pass[- ]?outs?"
            + "|graduating(?:\\s+(?:in|year|batch))?|year\\s+of\\s+(?:passing|graduation)|yop|graduation\\s+year)\\b\\s*(?:of|in|:|-|–)?\\s*" + YEARS);
    private static final Pattern YEAR_BATCH = Pattern.compile("(?i)\\b" + YEARS
            + "\\s*(?:batch|pass[- ]?outs?|passing\\s*out|graduates|graduating)\\b");
    private static final Pattern YEAR = Pattern.compile("20\\d{2}");

    private static final Pattern MANDATORY_SKILLS = Pattern.compile("(?i)^\\s*" + BULLET + "(?:skills?(?:\\s+(?:required|needed|set))?|required\\s+skills?"
            + "|mandatory\\s+skills?|must[- ]have(?:\\s+skills?)?|technical\\s+skills?(?:\\s+required)?|key\\s+skills?"
            + "|tech(?:nology)?\\s+stack)\\s*[:\\-–|]\\s*(?<v>.+)$");
    private static final Pattern PREFERRED_SKILLS = Pattern.compile("(?i)^\\s*" + BULLET + "(?:good[- ]to[- ]have(?:\\s+skills?)?|preferred(?:\\s+skills?)?"
            + "|nice[- ]to[- ]have|added\\s+advantage|desirable(?:\\s+skills?)?|bonus(?:\\s+skills?)?)\\s*[:\\-–|]\\s*(?<v>.+)$");
    private static final Pattern SKILL_FILLER = Pattern.compile("(?i)^(?:strong|good|basic|sound|solid|working)?\\s*"
            + "(?:knowledge|understanding|proficiency|experience|hands[- ]on(?:\\s+experience)?|familiarity|exposure)\\s+(?:of|in|with|on)\\s+");

    private static final Pattern DEADLINE_LINE = Pattern.compile("(?i)\\b(?:last\\s+date(?:\\s+(?:to|for|of)\\s+(?:register|registration|apply|applying|application|submission))?"
            + "|deadline(?:\\s+(?:to|for)\\s+(?:register|registration|apply|applying))?|registration\\s+(?:deadline|closes?|ends?|last\\s+date)"
            + "|register\\s+(?:by|before)|apply\\s+(?:by|before)|closes\\s+on|submit\\b[^.\\n]{0,30}?\\b(?:by|before))\\b\\s*(?:is|on|:|-|–|\\|)*\\s*(?<v>.+)$");
    /** In a follow-up, the date after "extended to" is the new one, even if the old date is also mentioned. */
    private static final Pattern NEW_DEADLINE = Pattern.compile("(?i)\\b(?:extended|revised|changed|postponed|preponed|moved|shifted)"
            + "\\s+(?:to|till|until|up\\s*to|upto)\\s+(?<v>.+)$|\\bnew\\s+(?:deadline|last\\s+date)\\s*(?:is|:|-|–)?\\s*(?<v2>.+)$"
            + "|\\b(?:extended|revised|changed|postponed|preponed|moved|shifted)\\s+from\\s+.+?\\s+(?:to|till|until)\\s+(?<v3>.+)$");
    private static final Pattern DATE_DMY_TEXT = Pattern.compile(
            "(?i)\\b(?<d>\\d{1,2})(?:st|nd|rd|th)?\\s*(?:of\\s+)?(?<mon>jan|feb|mar|apr|may|jun|jul|aug|sep|sept|oct|nov|dec)[a-z]*\\.?,?(?:\\s*(?<y>\\d{4}))?");
    private static final Pattern DATE_MDY_TEXT = Pattern.compile(
            "(?i)\\b(?<mon>jan|feb|mar|apr|may|jun|jul|aug|sep|sept|oct|nov|dec)[a-z]*\\.?\\s+(?<d>\\d{1,2})(?:st|nd|rd|th)?,?(?:\\s*(?<y>\\d{4}))?");
    private static final Pattern DATE_ISO = Pattern.compile("\\b(?<y>\\d{4})-(?<m>\\d{2})-(?<d>\\d{2})\\b");
    private static final Pattern DATE_NUMERIC = Pattern.compile("\\b(?<d>\\d{1,2})[/.-](?<m>\\d{1,2})[/.-](?<y>\\d{4})\\b");
    private static final Pattern TIME_12H = Pattern.compile("(?i)\\b(?<h>\\d{1,2})(?:[:.](?<min>\\d{2}))?\\s*(?<ap>a\\.?m\\.?|p\\.?m\\.?)(?![a-z])");
    private static final Pattern TIME_24H = Pattern.compile("\\b(?<h>[01]?\\d|2[0-3]):(?<min>[0-5]\\d)\\b");
    private static final Pattern IST = Pattern.compile("\\bIST\\b|(?i)\\bindian\\s+standard\\s+time\\b|\\+05:?30\\b");

    private static final Pattern URL = Pattern.compile("https?://[^\\s<>\"'()\\[\\]]+");
    private static final Pattern URL_CONTEXT = Pattern.compile("(?i)\\b(?:register|registration|apply|form|link|portal)\\b");
    private static final Pattern WEBSITE = Pattern.compile("(?i)\\b(?:website|web\\s*site|company\\s+(?:url|site))\\s*[:\\-–|]\\s*(?<v>https?://\\S+)");
    private static final Pattern BOND = Pattern.compile("(?i)\\b(?:service\\s+)?bond\\b|\\bservice\\s+agreement\\b");
    private static final Pattern EXTRA_CONDITION = Pattern.compile("(?i)\\b(?:(?:education(?:al)?|year)\\s+gaps?|gaps?\\s+(?:in\\s+education|years?)"
            + "|only\\s+(?:female|male|women|men|girls|boys)\\s+(?:candidates|students)"
            + "|diploma\\s+(?:holders|students)\\s+(?:are\\s+)?not\\s+eligible|lateral\\s+entry\\s+(?:students\\s+)?(?:are\\s+)?not\\s+eligible)\\b");

    @Override
    public String name() {
        return "MOCK";
    }

    @Override
    public String model() {
        return null;
    }

    @Override
    public String promptVersion() {
        return RULES_VERSION;
    }

    @Override
    public EmailCategory classify(EmailContent email) {
        String subject = email.subjectOrEmpty();
        String all = subject + "\n" + nullToEmpty(email.body());
        boolean driveSubject = DRIVE_WORDS.matcher(subject).find();

        if (CANCELLED.matcher(all).find()) {
            return EmailCategory.CANCELLATION;
        }
        if (DEADLINE_CHANGED.matcher(all).find()) {
            return EmailCategory.DEADLINE_CHANGE;
        }
        // A specific subject is a stronger signal than a word in the body ("Interview schedule"
        // emails often say "shortlisted candidates").
        if (SHORTLIST.matcher(subject).find()) {
            return EmailCategory.SHORTLIST;
        }
        if (!driveSubject && INTERVIEW_SUBJECT.matcher(subject).find()) {
            return EmailCategory.INTERVIEW_SCHEDULE;
        }
        if (!driveSubject && ASSESSMENT_SUBJECT.matcher(subject).find()) {
            return EmailCategory.ONLINE_ASSESSMENT;
        }
        if (SHORTLIST.matcher(all).find() && !driveSubject) {
            return EmailCategory.SHORTLIST;
        }
        if (RESULT_SUBJECT.matcher(subject).find() || RESULT_BODY.matcher(all).find()) {
            return EmailCategory.RESULT;
        }
        int signals = 0;
        for (Pattern signal : List.of(SIGNAL_COMPANY, SIGNAL_PAY, SIGNAL_ELIGIBILITY, SIGNAL_REGISTER, SIGNAL_ROLE)) {
            if (signal.matcher(all).find()) {
                signals++;
            }
        }
        boolean reminder = REMINDER.matcher(subject).find();
        if (signals < (reminder ? 2 : 3)) {
            return EmailCategory.UNRELATED;
        }
        if (EVENT.matcher(all).find() && !SIGNAL_PAY.matcher(all).find() && !ACADEMIC_CRITERIA.matcher(all).find()) {
            return EmailCategory.UNRELATED; // a webinar or talk, even if a company runs it
        }
        if (reminder) {
            return EmailCategory.REGISTRATION_REMINDER;
        }
        boolean internship = INTERN_WORD.matcher(subject).find()
                || INTERN_WORD.matcher(all).find() && !FULL_TIME_PAY.matcher(all).find();
        return internship ? EmailCategory.INTERNSHIP : EmailCategory.NEW_OPPORTUNITY;
    }

    @Override
    public List<RawOpportunity> extract(EmailContent email) {
        EmailCategory category = classify(email);
        List<String> lines = nullToEmpty(email.body()).lines().toList();
        List<Integer> companyStarts = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            if (COMPANY_LINE.matcher(lines.get(i)).find()) {
                companyStarts.add(i);
            }
        }
        if (companyStarts.size() < 2) {
            return List.of(new SectionReader(lines, List.of(), email, category, true).read());
        }
        // One email, several companies: each "Company:" line starts a section. Lines before the
        // first one (batch, common deadline), and any line saying "for all / for both", are a
        // shared fallback for every section.
        List<String> shared = new ArrayList<>(lines.subList(0, companyStarts.get(0)));
        for (String line : lines.subList(companyStarts.get(0), lines.size())) {
            if (SHARED_LINE.matcher(line).find()) {
                shared.add(line);
            }
        }
        List<RawOpportunity> result = new ArrayList<>();
        for (int s = 0; s < companyStarts.size(); s++) {
            int end = s + 1 < companyStarts.size() ? companyStarts.get(s + 1) : lines.size();
            result.add(new SectionReader(lines.subList(companyStarts.get(s), end), shared, email, category, false).read());
        }
        return result;
    }

    @Override
    public RawFollowUp extractFollowUp(EmailContent email) {
        List<String> lines = nullToEmpty(email.body()).lines().toList();
        // The subject is a fallback line: "Deadline extended to 20 Dec - Orbitron Systems".
        SectionReader reader = new SectionReader(lines, List.of(email.subjectOrEmpty()), email, EmailCategory.DEADLINE_CHANGE, false);
        String[] deadline = reader.newDeadline();
        return new RawFollowUp(deadline == null ? null : deadline[0], deadline == null ? null : Boolean.valueOf(deadline[1]),
                Map.copyOf(reader.evidence));
    }

    /** Reads one opportunity from a block of lines; falls back to shared lines when allowed. */
    private static final class SectionReader {
        private final List<String> lines;
        private final List<String> fallback;
        private final EmailContent email;
        private final EmailCategory category;
        private final boolean useSubject;
        private final Map<String, String> evidence = new LinkedHashMap<>();

        SectionReader(List<String> lines, List<String> fallback, EmailContent email, EmailCategory category, boolean useSubject) {
            this.lines = lines;
            this.fallback = fallback;
            this.email = email;
            this.category = category;
            this.useSubject = useSubject;
        }

        RawOpportunity read() {
            String company = company();
            String title = title();
            EmploymentType type = employmentType();
            Compensation ctc = compensation(CTC, "ctc", false).orElseGet(() -> compensation(BARE_LPA, "ctc", false).orElse(null));
            Compensation stipend = compensation(STIPEND, "stipend", true).orElse(null);
            BigDecimal cgpa = decimal("minCgpa", CGPA).orElseGet(() -> decimal("minCgpa", CGPA_AFTER).orElse(null));
            BigDecimal[] pct = percentages();
            Integer[] backlogs = backlogs();
            List<String> branches = branches();
            List<Integer> years = gradYears();
            List<String> mandatory = skills("mandatorySkills", MANDATORY_SKILLS);
            List<String> preferred = skills("preferredSkills", PREFERRED_SKILLS);
            String[] deadline = deadline();
            String link = registrationLink();
            String website = find(WEBSITE).map(h -> keep("companyWebsite", h, trimUrl(h.group("v")))).orElse(null);
            String bond = find(BOND).map(h -> keep("bondDetailsRaw", h, clip(h.line().strip()))).orElse(null);
            String extra = extraConditions();
            return new RawOpportunity(company, website, title, type == null ? null : type.name(), ctc, stipend, cgpa,
                    pct[0], pct[1], branches, years, backlogs[0], backlogs[1], mandatory, preferred,
                    deadline == null ? null : deadline[0], deadline == null ? null : Boolean.valueOf(deadline[1]),
                    link, bond, extra, Map.copyOf(evidence));
        }

        // ------------------------------------------------------------ company and role
        private String company() {
            Optional<Hit> line = find(COMPANY_LINE);
            if (line.isPresent()) {
                return keep("companyName", line.get(), cleanName(line.get().group("v")));
            }
            for (String text : searchLines()) {
                Matcher m = COMPANY_SENTENCE.matcher(text);
                while (m.find()) {
                    String name = cleanName(m.group("v"));
                    if (!NOT_COMPANIES.contains(name.toLowerCase(Locale.ROOT))) {
                        return keep("companyName", new Hit(m.toMatchResult(), text), name);
                    }
                }
            }
            if (useSubject) {
                for (String part : subjectParts()) {
                    if (!ROLE_WORD.matcher(part).find()) {
                        evidence.put("companyName", part);
                        return part;
                    }
                }
            }
            return null;
        }

        private String title() {
            Optional<Hit> hit = find(TITLE_LINE).or(() -> find(TITLE_SENTENCE));
            if (hit.isPresent()) {
                return keep("jobTitle", hit.get(), cleanName(hit.get().group("v")));
            }
            for (String text : searchLines()) {
                Matcher m = TITLE_HIRING.matcher(text);
                if (m.find() && ROLE_WORD.matcher(m.group("v")).find()) {
                    // "is recruiting Graduate Engineer Trainees" → the role is "Graduate Engineer Trainee"
                    String role = cleanName(m.group("v")).replaceAll("(?i)(engineer|trainee|analyst|developer|officer|intern|"
                            + "associate|consultant|designer|executive|manager|scientist|tester|programmer|specialist)s$", "$1");
                    return keep("jobTitle", new Hit(m.toMatchResult(), text), role);
                }
            }
            if (useSubject) {
                for (String part : subjectParts()) {
                    if (ROLE_WORD.matcher(part).find()) {
                        evidence.put("jobTitle", part);
                        return part;
                    }
                }
            }
            return null;
        }

        /** Subject split on separators, minus drive keywords, batch phrases and filler words. */
        private List<String> subjectParts() {
            String subject = email.subjectOrEmpty().replaceAll("(?i)^(?:\\s*(?:re|fwd?)\\s*:\\s*)+", "");
            List<String> parts = new ArrayList<>();
            for (String raw : subject.split("\\s+[-–|]\\s+|\\s*[:|(\\[\\]]\\s*|\\)\\s*")) {
                String part = raw.replaceAll("(?i)^(?:(?:on|off|pool)[- ]?)?(?:campus\\s+)?(?:placement|recruitment|hiring|internship)?\\s*"
                                + "(?:drive|recruitment|hiring|placement|opportunity|openings?)\\s*(?:for|of|by|at)?\\s*", "")
                        .replaceAll("(?i)\\s+(?:campus\\s+)?(?:placement|recruitment|hiring)?\\s*(?:drive|process|hiring|recruitment)$", "")
                        .replaceAll("(?i)^(?:register|apply|registration)\\s+(?:for|to)\\s+", "")
                        .replaceAll("(?i)\\s+by\\s+(?:today|tomorrow|tonight)$", "")
                        .strip();
                if (part.length() < 2 || part.length() > 80 || YEAR.matcher(part).find()
                        || part.matches("(?i).*\\b(?:batch|urgent|important|reminder|update|notice|announcement|registration"
                                + "|invitation|students?|registrations?|eligible|eligibility|internships?|interns?)\\b.*")
                        || !Character.isUpperCase(part.charAt(0))
                        || !email.subjectOrEmpty().contains(part)) {
                    continue;
                }
                parts.add(part);
            }
            return parts;
        }

        private EmploymentType employmentType() {
            Optional<Hit> typeLine = find(TYPE_LINE);
            if (typeLine.isPresent()) {
                String v = typeLine.get().group("v").toLowerCase(Locale.ROOT);
                EmploymentType type = v.contains("ppo") && v.contains("intern") ? EmploymentType.INTERN_PPO
                        : v.contains("intern") ? EmploymentType.INTERNSHIP
                        : v.contains("full") ? EmploymentType.FULL_TIME : null;
                if (type != null) {
                    return keep("employmentType", typeLine.get(), type);
                }
            }
            Optional<Hit> ppo = find(PPO);
            if (ppo.isPresent()) {
                return keep("employmentType", ppo.get(), EmploymentType.INTERN_PPO);
            }
            Optional<Hit> fullTime = find(FULL_TIME);
            if (fullTime.isPresent()) {
                return keep("employmentType", fullTime.get(), EmploymentType.FULL_TIME);
            }
            if (category == EmailCategory.INTERNSHIP) {
                if (useSubject && INTERN_WORD.matcher(email.subjectOrEmpty()).find()) {
                    evidence.put("employmentType", email.subjectOrEmpty().strip());
                    return EmploymentType.INTERNSHIP;
                }
                return find(INTERN_WORD).map(h -> keep("employmentType", h, EmploymentType.INTERNSHIP)).orElse(null);
            }
            return null;
        }

        // ------------------------------------------------------------ money
        private Optional<Compensation> compensation(Pattern pattern, String field, boolean monthly) {
            for (String text : searchLines()) {
                Matcher m = pattern.matcher(text);
                if (!m.find()) {
                    continue;
                }
                BigDecimal amount = new BigDecimal(m.group("amt").replace(",", ""));
                String unitText = m.group("unit") == null ? "" : m.group("unit").toLowerCase(Locale.ROOT);
                String unit;
                if (monthly) {
                    if (m.group("k") != null) {
                        amount = amount.multiply(BigDecimal.valueOf(1000));
                    }
                    unit = !unitText.isEmpty() || text.toLowerCase(Locale.ROOT).contains("month") ? "INR_PER_MONTH" : null;
                } else if (unitText.startsWith("l")) {
                    unit = "LPA";
                } else if (!unitText.isEmpty()) {
                    unit = "INR_PER_YEAR";
                } else {
                    unit = null;
                }
                String raw = clip(m.group().strip());
                keep(field, new Hit(m.toMatchResult(), text), null);
                return Optional.of(new Compensation(amount, unit, raw));
            }
            return Optional.empty();
        }

        // ------------------------------------------------------------ academics
        private Optional<BigDecimal> decimal(String field, Pattern pattern) {
            return find(pattern).map(h -> keep(field, h, new BigDecimal(h.group("v"))));
        }

        private BigDecimal[] percentages() {
            BigDecimal ten = decimal("minClass10Pct", TEN_PCT).orElse(null);
            BigDecimal twelve = decimal("minClass12Pct", TWELVE_PCT).orElse(null);
            if (ten == null || twelve == null) {
                Optional<Hit> both = find(BOTH_PCT).or(() -> find(THROUGHOUT_PCT));
                if (both.isPresent()) {
                    BigDecimal value = new BigDecimal(both.get().group("v"));
                    if (ten == null) {
                        ten = keep("minClass10Pct", both.get(), value);
                    }
                    if (twelve == null) {
                        twelve = keep("minClass12Pct", both.get(), value);
                    }
                }
            }
            return new BigDecimal[] {ten, twelve};
        }

        /** @return {max active, max historical}; {@code null} when the email does not say. */
        private Integer[] backlogs() {
            Optional<Hit> history = find(NO_HISTORY);
            if (history.isPresent()) {
                keep("maxHistoricalBacklogs", history.get(), null);
                keep("maxActiveBacklogs", history.get(), null);
                return new Integer[] {0, 0};
            }
            Optional<Hit> active = find(NO_ACTIVE).or(() -> find(NO_PLAIN)).or(() -> find(NO_ANY));
            if (active.isPresent()) {
                return new Integer[] {keep("maxActiveBacklogs", active.get(), 0), null};
            }
            for (Pattern pattern : List.of(MAX_BACKLOGS, N_BACKLOGS_ALLOWED, BACKLOG_COLON)) {
                Optional<Hit> hit = find(pattern);
                if (hit.isPresent()) {
                    String v = hit.get().group("v").toLowerCase(Locale.ROOT);
                    int value = v.matches("\\d+") ? Integer.parseInt(v) : 0;
                    return new Integer[] {keep("maxActiveBacklogs", hit.get(), value), null};
                }
            }
            return new Integer[] {null, null};
        }

        private List<String> branches() {
            Optional<Hit> line = find(BRANCH_LINE);
            if (line.isPresent()) {
                String value = line.get().group("v").strip();
                return keep("eligibleBranchesRaw", line.get(), List.of(clip(value)));
            }
            Optional<Hit> all = find(ALL_BRANCHES);
            if (all.isPresent()) {
                return keep("eligibleBranchesRaw", all.get(), List.of(all.get().group().strip()));
            }
            // "Eligibility: ECE and EEE students, CGPA 8.0 and above" → keep only the pieces that name branches.
            Optional<Hit> eligibility = find(ELIGIBILITY_LINE);
            if (eligibility.isPresent()) {
                List<String> pieces = java.util.Arrays.stream(eligibility.get().group("v").split("[,;]"))
                        .map(String::strip)
                        .filter(p -> BRANCH_TOKEN.matcher(p).find()
                                && !p.matches("(?i).*(?:cgpa|%|\\bbatch\\b|backlog|\\d).*"))
                        .toList();
                if (!pieces.isEmpty()) {
                    return keep("eligibleBranchesRaw", eligibility.get(), List.of(clip(String.join(", ", pieces))));
                }
            }
            return null;
        }

        private List<Integer> gradYears() {
            Optional<Hit> hit = find(BATCH).or(() -> find(YEAR_BATCH));
            if (hit.isEmpty() && useSubject) {
                Matcher m = YEAR_BATCH.matcher(email.subjectOrEmpty());
                if (m.find()) {
                    hit = Optional.of(new Hit(m.toMatchResult(), email.subjectOrEmpty()));
                }
            }
            return hit.map(h -> {
                Set<Integer> years = new LinkedHashSet<>();
                Matcher y = YEAR.matcher(h.group("v"));
                while (y.find()) {
                    years.add(Integer.parseInt(y.group()));
                }
                return keep("gradYears", h, List.copyOf(years));
            }).orElse(null);
        }

        private List<String> skills(String field, Pattern pattern) {
            return find(pattern).map(h -> keep(field, h, splitSkills(h.group("v")))).filter(list -> !list.isEmpty()).orElse(null);
        }

        // ------------------------------------------------------------ deadline and links
        /** @return {ISO local date or date-time, timezone stated?} or {@code null}. */
        private String[] deadline() {
            for (String text : searchLines()) {
                Matcher line = DEADLINE_LINE.matcher(text);
                if (!line.find()) {
                    continue;
                }
                String value = line.group("v");
                Optional<LocalDate> date = parseDate(value);
                if (date.isEmpty()) {
                    continue;
                }
                Optional<LocalTime> time = parseTime(value);
                keep("registrationDeadline", new Hit(line.toMatchResult(), text), null);
                String iso = time.map(t -> date.get().atTime(t).toString()).orElse(date.get().toString());
                return new String[] {iso, String.valueOf(IST.matcher(value).find())};
            }
            return null;
        }

        /** The new deadline in a follow-up; falls back to an ordinary "last date" line. */
        String[] newDeadline() {
            for (String text : searchLines()) {
                Matcher m = NEW_DEADLINE.matcher(text);
                if (!m.find()) {
                    continue;
                }
                String value = m.group("v") != null ? m.group("v") : m.group("v2") != null ? m.group("v2") : m.group("v3");
                Optional<LocalDate> date = parseDate(value);
                if (date.isPresent()) {
                    Optional<LocalTime> time = parseTime(value);
                    keep("registrationDeadline", new Hit(m.toMatchResult(), text), null);
                    String iso = time.map(t -> date.get().atTime(t).toString()).orElse(date.get().toString());
                    return new String[] {iso, String.valueOf(IST.matcher(value).find())};
                }
            }
            return deadline();
        }

        private Optional<LocalDate> parseDate(String text) {
            Matcher iso = DATE_ISO.matcher(text);
            if (iso.find()) {
                return safeDate(Integer.parseInt(iso.group("y")), Integer.parseInt(iso.group("m")), Integer.parseInt(iso.group("d")));
            }
            Matcher numeric = DATE_NUMERIC.matcher(text);
            if (numeric.find()) { // India writes day/month/year
                return safeDate(Integer.parseInt(numeric.group("y")), Integer.parseInt(numeric.group("m")),
                        Integer.parseInt(numeric.group("d")));
            }
            for (Pattern pattern : List.of(DATE_DMY_TEXT, DATE_MDY_TEXT)) {
                Matcher m = pattern.matcher(text);
                if (m.find()) {
                    int month = monthOf(m.group("mon"));
                    int day = Integer.parseInt(m.group("d"));
                    if (m.group("y") != null) {
                        return safeDate(Integer.parseInt(m.group("y")), month, day);
                    }
                    // No year: the next such date on or after the email's date (minus a week of slack).
                    LocalDate received = LocalDate.ofInstant(email.receivedAt(), INDIA);
                    Optional<LocalDate> candidate = safeDate(received.getYear(), month, day);
                    if (candidate.isPresent() && candidate.get().isBefore(received.minusDays(7))) {
                        candidate = safeDate(received.getYear() + 1, month, day);
                    }
                    return candidate;
                }
            }
            return Optional.empty();
        }

        private static Optional<LocalTime> parseTime(String text) {
            Matcher twelve = TIME_12H.matcher(text);
            if (twelve.find()) {
                int hour = Integer.parseInt(twelve.group("h"));
                int minute = twelve.group("min") == null ? 0 : Integer.parseInt(twelve.group("min"));
                if (hour < 1 || hour > 12 || minute > 59) {
                    return Optional.empty();
                }
                boolean pm = twelve.group("ap").toLowerCase(Locale.ROOT).startsWith("p");
                return Optional.of(LocalTime.of(hour % 12 + (pm ? 12 : 0), minute));
            }
            Matcher twentyFour = TIME_24H.matcher(text);
            if (twentyFour.find()) {
                return Optional.of(LocalTime.of(Integer.parseInt(twentyFour.group("h")), Integer.parseInt(twentyFour.group("min"))));
            }
            if (text.toLowerCase(Locale.ROOT).contains("noon")) {
                return Optional.of(LocalTime.NOON);
            }
            if (text.toLowerCase(Locale.ROOT).contains("midnight")) {
                return Optional.of(LocalTime.of(23, 59));
            }
            return Optional.empty();
        }

        private String registrationLink() {
            String first = null;
            String firstLine = null;
            for (String text : searchLines()) {
                Matcher m = URL.matcher(text);
                while (m.find()) {
                    String url = trimUrl(m.group());
                    if (URL_CONTEXT.matcher(text).find()) {
                        evidence.put("registrationLink", url);
                        return url;
                    }
                    if (first == null && !WEBSITE.matcher(text).find()) {
                        first = url;
                        firstLine = text;
                    }
                }
            }
            if (first != null && firstLine != null) {
                evidence.put("registrationLink", first);
            }
            return first;
        }

        private String extraConditions() {
            List<String> found = new ArrayList<>();
            for (String text : searchLines()) {
                if (EXTRA_CONDITION.matcher(text).find() && found.size() < 3) {
                    found.add(text.strip());
                }
            }
            if (found.isEmpty()) {
                return null;
            }
            evidence.put("extraConditionsRaw", clip(found.get(0)));
            return clip(String.join(" | ", found));
        }

        // ------------------------------------------------------------ helpers
        private List<String> searchLines() {
            if (fallback.isEmpty()) {
                return lines;
            }
            List<String> all = new ArrayList<>(lines);
            all.addAll(fallback);
            return all;
        }

        private Optional<Hit> find(Pattern pattern) {
            for (String text : searchLines()) {
                Matcher m = pattern.matcher(text);
                if (m.find()) {
                    return Optional.of(new Hit(m.toMatchResult(), text));
                }
            }
            return Optional.empty();
        }

        /** Records the quote for {@code field} and returns {@code value} (so callers can inline it). */
        private <T> T keep(String field, Hit hit, T value) {
            String line = hit.line().strip();
            evidence.put(field, line.length() <= MAX_EVIDENCE ? line : clip(hit.group().strip()));
            return value;
        }
    }

    private record Hit(MatchResult match, String line) {
        String group() {
            return match.group();
        }

        String group(String name) {
            return match.group(name);
        }
    }

    // ---------------------------------------------------------------- static helpers
    static List<String> splitSkills(String text) {
        String protectedText = text.replaceAll("\\(.*?\\)", " ")
                .replaceAll("(?i)ci\\s*/\\s*cd", "CI-CD")
                .replaceAll("(?i)data\\s+structures\\s*(?:and|&)\\s*algorithms", "Data Structures and Algorithms")
                .replaceAll("(?i)\\b(?:etc|e\\.t\\.c)\\.?", "");
        List<String> skills = new ArrayList<>();
        for (String part : protectedText.split("\\s*(?:,|;|\\||/|\\s&\\s|\\sand\\s(?!Algorithms)|\\sor\\s)\\s*")) {
            String skill = SKILL_FILLER.matcher(part.strip()).replaceFirst("")
                    .replace("CI-CD", "CI/CD")
                    .replaceAll("[.:]+$", "")
                    .strip();
            if (!skill.isEmpty() && skill.length() <= 80 && skills.size() < 30) {
                skills.add(skill);
            }
        }
        return skills;
    }

    static String cleanName(String raw) {
        return raw.replaceAll("^(?i:\\s*m/s\\.?\\s*)", "")
                .replaceAll("^[\\s*•\\-–]+|[\\s*.,;:\\-–]+$", "").replaceAll("\\s+", " ");
    }

    private static String trimUrl(String url) {
        return url.replaceAll("[.,;:!?)\\]]+$", "");
    }

    private static String clip(String text) {
        return text.length() <= MAX_EVIDENCE ? text : text.substring(0, MAX_EVIDENCE);
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }

    private static int monthOf(String text) {
        String prefix = text.substring(0, 3).toLowerCase(Locale.ROOT);
        for (Month month : Month.values()) {
            if (month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH).toLowerCase(Locale.ROOT).equals(prefix)) {
                return month.getValue();
            }
        }
        throw new IllegalArgumentException("not a month: " + text);
    }

    private static Optional<LocalDate> safeDate(int year, int month, int day) {
        try {
            return Optional.of(LocalDate.of(year, month, day));
        } catch (java.time.DateTimeException e) {
            return Optional.empty();
        }
    }
}
