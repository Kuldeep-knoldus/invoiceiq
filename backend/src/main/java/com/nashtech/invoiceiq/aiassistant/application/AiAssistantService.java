package com.nashtech.invoiceiq.aiassistant.application;

import com.nashtech.invoiceiq.analytics.application.AnalyticsService;
import com.nashtech.invoiceiq.common.application.TenantContext;
import com.nashtech.invoiceiq.common.domain.AuthenticatedPrincipal;
import com.nashtech.invoiceiq.common.infrastructure.AiProperties;
import com.nashtech.invoiceiq.common.infrastructure.GeminiClient;
import com.nashtech.invoiceiq.common.infrastructure.PromptLoader;
import com.nashtech.invoiceiq.invoice.application.InvoiceFacade;
import com.nashtech.invoiceiq.invoice.domain.InvoiceStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.Month;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Tenant-scoped read-only financial Q&A assistant (FR-062, FR-063, docs/04 §B2-B3).
 * Uses a 4-way intent router (small talk, uncertain/noise, structured AP fast-path,
 * and optional LLM fallback) so standard queries and casual speech require zero LLM calls.
 */
@Slf4j
@Service
public class AiAssistantService {

    private static final String ASSISTANT_PROMPT_RESOURCE = "prompts/financial-assistant-v1.txt";
    private static final String ASSISTANT_PROMPT_TEMPLATE = PromptLoader.load(ASSISTANT_PROMPT_RESOURCE);
    private static final DateTimeFormatter HUMAN_DATE_FORMAT =
            DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH);

    private static final Pattern SMALL_TALK_PATTERN = Pattern.compile(
            "^(?:hi+|hello+|hey+|good\\s+(?:morning|afternoon|evening|night)|how\\s+are\\s+you|how\\s+is\\s+it\\s+going|what'?s\\s+up|thanks|thank\\s+you|good\\s+job|nice|great|awesome|cool|ok(?:ay)?|bye|goodbye|see\\s+you|who\\s+are\\s+you|what\\s+can\\s+you\\s+do|help|what\\s+are\\s+you\\s+listening|are\\s+you\\s+listening|listening)\\b[\\s?!.,]*$",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern UNCERTAIN_NOISE_PATTERN = Pattern.compile(
            "^(?:i\\s+don'?t\\s+know|don'?t\\s+know|dunno|not\\s+sure|no\\s+idea|nothing|never\\s*mind|cancel|skip|um+|uh+|uhh+|hmm+|err+|ah+|test(?:ing)?|what\\??|huh\\??)\\b[\\s?!.,]*$",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern AP_DOMAIN_KEYWORD_PATTERN = Pattern.compile(
            "\\b(?:invoices?|approvals?|approve|approved|pending|rejected|failed|cancelled|canceled|review|totals?|amounts?|spend(?:ing)?|counts?|summary|summarize|status(?:es)?|breakdown|vendors?|purchase\\s+orders?|pos?|reports?|overdue|duplicates?)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern LAST_N_DAYS_PATTERN =
            Pattern.compile("\\b(?:last|past)\\s+(\\d{1,3})\\s+days?\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern ISO_DATE_PATTERN = Pattern.compile("\\b(\\d{4}-\\d{2}-\\d{2})\\b");
    private static final Pattern MONTH_DAY_PATTERN = Pattern.compile(
            "\\b(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:tember)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\\s+(\\d{1,2})(?:st|nd|rd|th)?(?:,?\\s*(\\d{4}))?\\b",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern DAY_MONTH_PATTERN = Pattern.compile(
            "\\b(\\d{1,2})(?:st|nd|rd|th)?\\s+(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:tember)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)(?:,?\\s*(\\d{4}))?\\b",
            Pattern.CASE_INSENSITIVE
    );

    private final AnalyticsService analyticsService;
    private final AiProperties aiProperties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public AiAssistantService(
            AnalyticsService analyticsService,
            AiProperties aiProperties,
            ObjectMapper objectMapper
    ) {
        this.analyticsService = analyticsService;
        this.aiProperties = aiProperties;
        this.objectMapper = objectMapper;
        this.restClient = GeminiClient.buildRestClient(aiProperties, Duration.ofSeconds(3));
    }

    public enum QueryIntent {
        SMALL_TALK,
        UNCERTAIN_OR_NOISE,
        STRUCTURED_AP_QUERY,
        OPEN_ENDED_OR_OFF_TOPIC
    }

    @Transactional(readOnly = true)
    public AssistantResponse answerQuestion(String question, LocalDate fromDate, LocalDate toDate) {
        AuthenticatedPrincipal principal = TenantContext.requirePrincipal();
        String normalizedQuestion = question == null ? "" : question.trim();
        LocalDate today = LocalDate.now(ZoneOffset.UTC);

        LocalDate effectiveFrom = fromDate;
        LocalDate effectiveTo = toDate;
        Optional<DateRange> parsedRange = Optional.empty();
        if (effectiveFrom == null && effectiveTo == null) {
            parsedRange = extractDateRangeFromQuestion(normalizedQuestion, today);
            if (parsedRange.isPresent()) {
                effectiveFrom = parsedRange.get().from();
                effectiveTo = parsedRange.get().to();
            }
        }

        QueryIntent intent = classifyIntent(normalizedQuestion, parsedRange.isPresent());
        LocalDate displayTo = effectiveTo != null ? effectiveTo : today;
        LocalDate displayFrom = effectiveFrom != null ? effectiveFrom : displayTo.minusDays(30);

        if (intent == QueryIntent.SMALL_TALK) {
            return new AssistantResponse(
                    principal.organizationId(),
                    question,
                    buildSmallTalkReply(normalizedQuestion),
                    displayFrom,
                    displayTo,
                    List.of(),
                    List.of("intent.smallTalk")
            );
        }

        if (intent == QueryIntent.UNCERTAIN_OR_NOISE) {
            return new AssistantResponse(
                    principal.organizationId(),
                    question,
                    "No problem! You can ask me things like \"How many invoices are pending approval?\", \"Show failed invoices this week\", or \"Summarize totals from Dec 1 to Dec 5\".",
                    displayFrom,
                    displayTo,
                    List.of(),
                    List.of("intent.clarify")
            );
        }

        if (intent == QueryIntent.OPEN_ENDED_OR_OFF_TOPIC) {
            return handleOpenEndedOrOffTopic(principal, question, effectiveFrom, effectiveTo, displayFrom, displayTo);
        }

        AnalyticsService.DashboardSummaryView dashboard = analyticsService.getDashboard(effectiveFrom, effectiveTo);

        if (dashboard.totalInvoiceCount() == 0) {
            String emptySummary = "No invoices were found for your organization between %s and %s."
                    .formatted(formatDate(dashboard.fromDate()), formatDate(dashboard.toDate()));
            return new AssistantResponse(
                    principal.organizationId(),
                    question,
                    emptySummary,
                    dashboard.fromDate(),
                    dashboard.toDate(),
                    List.of(),
                    List.of("analytics.getDashboard")
            );
        }

        Set<InvoiceStatus> requestedStatuses = detectRequestedStatuses(normalizedQuestion);
        List<InvoiceFacade.StatusAggregate> relevantBreakdown = requestedStatuses.isEmpty()
                ? dashboard.statusBreakdown()
                : dashboard.statusBreakdown().stream()
                        .filter(row -> requestedStatuses.contains(row.status()))
                        .toList();

        String answer = buildDeterministicAnswer(
                dashboard.fromDate(),
                dashboard.toDate(),
                dashboard.totalInvoiceCount(),
                requestedStatuses,
                relevantBreakdown
        );

        return new AssistantResponse(
                principal.organizationId(),
                question,
                answer,
                dashboard.fromDate(),
                dashboard.toDate(),
                relevantBreakdown,
                List.of("analytics.getDashboard")
        );
    }

    QueryIntent classifyIntent(String normalizedQuestion, boolean hasParsedDateRange) {
        if (normalizedQuestion.length() < 3 || UNCERTAIN_NOISE_PATTERN.matcher(normalizedQuestion).matches()) {
            return QueryIntent.UNCERTAIN_OR_NOISE;
        }
        if (SMALL_TALK_PATTERN.matcher(normalizedQuestion).matches()) {
            return QueryIntent.SMALL_TALK;
        }
        if (hasParsedDateRange
                || !detectRequestedStatuses(normalizedQuestion).isEmpty()
                || AP_DOMAIN_KEYWORD_PATTERN.matcher(normalizedQuestion).find()) {
            return QueryIntent.STRUCTURED_AP_QUERY;
        }
        return QueryIntent.OPEN_ENDED_OR_OFF_TOPIC;
    }

    private AssistantResponse handleOpenEndedOrOffTopic(
            AuthenticatedPrincipal principal,
            String question,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            LocalDate displayFrom,
            LocalDate displayTo
    ) {
        String guardrail = "I'm your InvoiceIQ Accounts Payable agent, so I can only answer questions about your organization's invoices, approvals, and spend. Try asking \"Summarize invoice counts by status\" or \"How many invoices are pending approval?\".";
        if (!isLlmEnabled()) {
            return new AssistantResponse(
                    principal.organizationId(),
                    question,
                    guardrail,
                    displayFrom,
                    displayTo,
                    List.of(),
                    List.of("intent.guardrail")
            );
        }

        AnalyticsService.DashboardSummaryView dashboard = analyticsService.getDashboard(effectiveFrom, effectiveTo);
        String llmAnswer = tryGeminiAnswer(question, dashboard, dashboard.statusBreakdown(), guardrail);
        return new AssistantResponse(
                principal.organizationId(),
                question,
                llmAnswer,
                dashboard.fromDate(),
                dashboard.toDate(),
                List.of(),
                List.of("analytics.getDashboard", "llm.assistant")
        );
    }

    private boolean isLlmEnabled() {
        return aiProperties.assistantUseLlm()
                && "gemini".equalsIgnoreCase(aiProperties.provider())
                && aiProperties.apiKey() != null
                && !aiProperties.apiKey().isBlank();
    }

    private static String buildSmallTalkReply(String normalizedQuestion) {
        String lower = normalizedQuestion.toLowerCase(Locale.ENGLISH);
        if (lower.startsWith("thank")) {
            return "You're welcome! Let me know if you need any other invoice or approval insights.";
        }
        if (lower.startsWith("bye") || lower.startsWith("goodbye") || lower.startsWith("see you")) {
            return "Goodbye! I'm here whenever you want to review your Accounts Payable metrics.";
        }
        if (lower.contains("how are you") || lower.contains("how is it going") || lower.contains("what's up")) {
            return "I'm doing great and ready to help! Ask me about your invoice counts, pending approvals, or failed items.";
        }
        return "I'm listening! Ask me about your organization's invoice counts, totals, pending approvals, failed or needs-review items, or say \"last 7 days\" or \"from Dec 1 to Dec 5\".";
    }

    static Optional<DateRange> extractDateRangeFromQuestion(String question, LocalDate today) {
        if (question == null || question.isBlank()) {
            return Optional.empty();
        }
        String lower = question.toLowerCase(Locale.ENGLISH);

        if (lower.contains("today")) {
            return Optional.of(new DateRange(today, today));
        }
        if (lower.contains("yesterday")) {
            LocalDate y = today.minusDays(1);
            return Optional.of(new DateRange(y, y));
        }

        Matcher lastNDays = LAST_N_DAYS_PATTERN.matcher(lower);
        if (lastNDays.find()) {
            int days = Math.max(1, Math.min(365, Integer.parseInt(lastNDays.group(1))));
            return Optional.of(new DateRange(today.minusDays(days - 1L), today));
        }
        if (lower.contains("this week")) {
            LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            return Optional.of(new DateRange(monday, today));
        }
        if (lower.contains("last week")) {
            LocalDate lastMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(1);
            return Optional.of(new DateRange(lastMonday, lastMonday.plusDays(6)));
        }
        if (lower.contains("this month")) {
            return Optional.of(new DateRange(today.withDayOfMonth(1), today));
        }
        if (lower.contains("last month")) {
            LocalDate first = today.minusMonths(1).withDayOfMonth(1);
            return Optional.of(new DateRange(first, first.withDayOfMonth(first.lengthOfMonth())));
        }

        Matcher iso = ISO_DATE_PATTERN.matcher(question);
        List<LocalDate> isoDates = new java.util.ArrayList<>();
        while (iso.find()) {
            isoDates.add(LocalDate.parse(iso.group(1)));
        }
        if (isoDates.size() >= 2) {
            LocalDate a = isoDates.get(0);
            LocalDate b = isoDates.get(1);
            return Optional.of(a.isAfter(b) ? new DateRange(b, a) : new DateRange(a, b));
        }
        if (isoDates.size() == 1) {
            return Optional.of(new DateRange(isoDates.get(0), today));
        }

        List<LocalDate> namedDates = parseNamedDates(question, today.getYear());
        if (namedDates.size() >= 2) {
            LocalDate a = namedDates.get(0);
            LocalDate b = namedDates.get(1);
            return Optional.of(a.isAfter(b) ? new DateRange(b, a) : new DateRange(a, b));
        }
        if (namedDates.size() == 1) {
            return Optional.of(new DateRange(namedDates.get(0), today));
        }

        return Optional.empty();
    }

    private static List<LocalDate> parseNamedDates(String question, int defaultYear) {
        List<LocalDate> dates = new java.util.ArrayList<>();
        Matcher md = MONTH_DAY_PATTERN.matcher(question);
        while (md.find()) {
            Month m = parseMonth(md.group(1));
            int day = Integer.parseInt(md.group(2));
            int year = md.group(3) != null ? Integer.parseInt(md.group(3)) : defaultYear;
            if (m != null && day >= 1 && day <= m.maxLength()) {
                dates.add(LocalDate.of(year, m, Math.min(day, m.length(java.time.Year.isLeap(year)))));
            }
        }
        if (!dates.isEmpty()) {
            return dates;
        }
        Matcher dm = DAY_MONTH_PATTERN.matcher(question);
        while (dm.find()) {
            int day = Integer.parseInt(dm.group(1));
            Month m = parseMonth(dm.group(2));
            int year = dm.group(3) != null ? Integer.parseInt(dm.group(3)) : defaultYear;
            if (m != null && day >= 1 && day <= m.maxLength()) {
                dates.add(LocalDate.of(year, m, Math.min(day, m.length(java.time.Year.isLeap(year)))));
            }
        }
        return dates;
    }

    private static Month parseMonth(String raw) {
        String key = raw.substring(0, 3).toLowerCase(Locale.ENGLISH);
        return switch (key) {
            case "jan" -> Month.JANUARY;
            case "feb" -> Month.FEBRUARY;
            case "mar" -> Month.MARCH;
            case "apr" -> Month.APRIL;
            case "may" -> Month.MAY;
            case "jun" -> Month.JUNE;
            case "jul" -> Month.JULY;
            case "aug" -> Month.AUGUST;
            case "sep" -> Month.SEPTEMBER;
            case "oct" -> Month.OCTOBER;
            case "nov" -> Month.NOVEMBER;
            case "dec" -> Month.DECEMBER;
            default -> null;
        };
    }

    private Set<InvoiceStatus> detectRequestedStatuses(String question) {
        String lower = question.toLowerCase(Locale.ENGLISH);
        EnumSet<InvoiceStatus> statuses = EnumSet.noneOf(InvoiceStatus.class);

        if (lower.contains("failed") || lower.contains("error")) {
            statuses.add(InvoiceStatus.FAILED);
        }
        if (lower.contains("needs-review") || lower.contains("needs review") || lower.contains("review")) {
            statuses.add(InvoiceStatus.NEEDS_REVIEW);
        }
        if (lower.contains("attention") || lower.contains("issue") || lower.contains("problem")) {
            statuses.add(InvoiceStatus.FAILED);
            statuses.add(InvoiceStatus.NEEDS_REVIEW);
        }
        if (lower.contains("pending") || lower.contains("waiting")) {
            statuses.add(InvoiceStatus.PENDING_APPROVAL);
        }
        if (lower.contains("ready for approval") || lower.contains("ready-for-approval")) {
            statuses.add(InvoiceStatus.READY_FOR_APPROVAL);
        }
        if (lower.contains("approval") && !lower.contains("approved") && !lower.contains("pending")) {
            statuses.add(InvoiceStatus.PENDING_APPROVAL);
            statuses.add(InvoiceStatus.READY_FOR_APPROVAL);
        }
        if (lower.contains("approved")) {
            statuses.add(InvoiceStatus.APPROVED);
        }
        if (lower.contains("rejected")) {
            statuses.add(InvoiceStatus.REJECTED);
        }
        if (lower.contains("cancelled") || lower.contains("canceled")) {
            statuses.add(InvoiceStatus.CANCELLED);
        }
        return statuses;
    }

    private String buildDeterministicAnswer(
            LocalDate fromDate,
            LocalDate toDate,
            long totalInvoiceCount,
            Set<InvoiceStatus> requestedStatuses,
            List<InvoiceFacade.StatusAggregate> relevantBreakdown
    ) {
        String rangeLabel = "%s to %s".formatted(formatDate(fromDate), formatDate(toDate));

        if (!requestedStatuses.isEmpty() && relevantBreakdown.isEmpty()) {
            String requestedLabel = requestedStatuses.stream()
                    .map(AiAssistantService::humanizeStatus)
                    .collect(Collectors.joining(" or "));
            return "There are no **%s** invoices between %s.".formatted(requestedLabel, rangeLabel);
        }

        long matchingCount = relevantBreakdown.stream().mapToLong(InvoiceFacade.StatusAggregate::count).sum();
        String bulletLines = relevantBreakdown.stream()
                .map(row -> "- **%s (%s):** %s totaling `%s`"
                        .formatted(
                                humanizeStatus(row.status()),
                                row.currencyCode(),
                                formatInvoiceCount(row.count()),
                                formatAmount(row.currencyCode(), row.totalAmount())
                        ))
                .collect(Collectors.joining("\n"));

        if (!requestedStatuses.isEmpty()) {
            return "Between %s, you have **%s** matching your query:\n%s"
                    .formatted(rangeLabel, formatInvoiceCount(matchingCount), bulletLines);
        }

        return "Between %s, your organization has **%s**:\n%s"
                .formatted(rangeLabel, formatInvoiceCount(totalInvoiceCount), bulletLines);
    }

    private static String humanizeStatus(InvoiceStatus status) {
        return switch (status) {
            case UPLOADED -> "Uploaded";
            case QUEUED -> "Queued";
            case PROCESSING -> "Processing";
            case EXTRACTED -> "Extracted";
            case VALIDATING -> "Validating";
            case NEEDS_REVIEW -> "Needs Review";
            case READY_FOR_APPROVAL -> "Ready for Approval";
            case PENDING_APPROVAL -> "Pending Approval";
            case APPROVED -> "Approved";
            case REJECTED -> "Rejected";
            case FAILED -> "Failed";
            case CANCELLED -> "Cancelled";
        };
    }

    private static String formatInvoiceCount(long count) {
        return count == 1 ? "1 invoice" : "%d invoices".formatted(count);
    }

    private static String formatDate(LocalDate date) {
        return date == null ? "" : HUMAN_DATE_FORMAT.format(date);
    }

    private static String formatAmount(String currencyCode, BigDecimal amount) {
        BigDecimal safe = (amount == null ? BigDecimal.ZERO : amount).setScale(2, RoundingMode.HALF_UP);
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.US);
        nf.setMinimumFractionDigits(2);
        nf.setMaximumFractionDigits(2);
        return "%s %s".formatted(currencyCode, nf.format(safe));
    }

    private String tryGeminiAnswer(
            String question,
            AnalyticsService.DashboardSummaryView dashboard,
            List<InvoiceFacade.StatusAggregate> relevantBreakdown,
            String deterministicFallback
    ) {
        try {
            log.info("Calling Gemini Financial Q&A [model={}]", aiProperties.model());
            var scopedView = new AnalyticsService.DashboardSummaryView(
                    dashboard.fromDate(),
                    dashboard.toDate(),
                    relevantBreakdown.stream().mapToLong(InvoiceFacade.StatusAggregate::count).sum(),
                    relevantBreakdown
            );
            String contextJson = objectMapper.writeValueAsString(scopedView);
            Map<String, Object> body = buildAssistantRequestBody(question, contextJson);
            Map<String, Object> response = GeminiClient.postGenerateContent(restClient, aiProperties, body);
            return GeminiClient.extractFirstText(response).orElse(deterministicFallback);
        } catch (Exception ex) {
            log.debug("Gemini assistant fallback to deterministic summary: {}", ex.getMessage());
        }
        return deterministicFallback;
    }

    private Map<String, Object> buildAssistantRequestBody(String question, String contextJson) {
        String prompt = ASSISTANT_PROMPT_TEMPLATE
                .replace("{{DATA}}", contextJson)
                .replace("{{QUESTION}}", question);

        return Map.of(
                "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))),
                "generationConfig", Map.of(
                        "temperature", aiProperties.temperature(),
                        "maxOutputTokens", aiProperties.maxTokens()
                )
        );
    }

    public record DateRange(LocalDate from, LocalDate to) {
    }

    public record AssistantResponse(
            java.util.UUID organizationId,
            String question,
            String answer,
            LocalDate appliedFromDate,
            LocalDate appliedToDate,
            List<InvoiceFacade.StatusAggregate> data,
            List<String> toolsUsed
    ) {
    }
}
