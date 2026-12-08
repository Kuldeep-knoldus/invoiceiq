package com.nashtech.invoiceiq.aiassistant;

import com.nashtech.invoiceiq.aiassistant.application.AiAssistantService;
import com.nashtech.invoiceiq.analytics.application.AnalyticsService;
import com.nashtech.invoiceiq.common.domain.AuthenticatedPrincipal;
import com.nashtech.invoiceiq.common.domain.Role;
import com.nashtech.invoiceiq.common.infrastructure.AiProperties;
import com.nashtech.invoiceiq.invoice.application.InvoiceFacade;
import com.nashtech.invoiceiq.invoice.domain.InvoiceStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AiAssistantServiceTests {

    private AnalyticsService analyticsService;
    private AiAssistantService assistantService;

    @BeforeEach
    void setUp() {
        analyticsService = mock(AnalyticsService.class);
        AiProperties aiProperties = new AiProperties(
                "stub", "https://generativelanguage.googleapis.com", "", "gemini-2.5-flash", 0.1, 10, 512, false);
        assistantService = new AiAssistantService(analyticsService, aiProperties, new ObjectMapper());
        UUID orgId = UUID.randomUUID();
        var principal = new AuthenticatedPrincipal(UUID.randomUUID(), orgId, "user@test.local", Role.USER);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, List.of())
        );
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void answersFailedAndNeedsReviewSpecificallyWithHumanizedText() {
        when(analyticsService.getDashboard(any(), any())).thenReturn(new AnalyticsService.DashboardSummaryView(
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 5),
                19,
                List.of(
                        new InvoiceFacade.StatusAggregate(InvoiceStatus.APPROVED, "INR", 4, new BigDecimal("980.0000")),
                        new InvoiceFacade.StatusAggregate(InvoiceStatus.NEEDS_REVIEW, "INR", 2, new BigDecimal("100.0000")),
                        new InvoiceFacade.StatusAggregate(InvoiceStatus.FAILED, "INR", 7, BigDecimal.ZERO)
                )
        ));

        AiAssistantService.AssistantResponse response =
                assistantService.answerQuestion("Are there any failed or needs-review invoices?", null, null);

        assertThat(response.data()).hasSize(2);
        assertThat(response.answer()).contains("9 invoices");
        assertThat(response.answer()).contains("Needs Review");
        assertThat(response.answer()).contains("Failed");
        assertThat(response.answer()).doesNotContain("Approved");
        assertThat(response.answer()).doesNotContain("invoice(s)");
        assertThat(response.answer()).doesNotContain("NEEDS_REVIEW");
        assertThat(response.answer()).contains("INR 100.00");
    }

    @Test
    void answersPendingOnlyWhenAskedAboutPendingApprovals() {
        when(analyticsService.getDashboard(any(), any())).thenReturn(new AnalyticsService.DashboardSummaryView(
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 7),
                10,
                List.of(
                        new InvoiceFacade.StatusAggregate(InvoiceStatus.APPROVED, "INR", 6, new BigDecimal("1200.00")),
                        new InvoiceFacade.StatusAggregate(InvoiceStatus.PENDING_APPROVAL, "INR", 3, new BigDecimal("450.00")),
                        new InvoiceFacade.StatusAggregate(InvoiceStatus.FAILED, "INR", 1, BigDecimal.ZERO)
                )
        ));

        AiAssistantService.AssistantResponse response =
                assistantService.answerQuestion("How many invoices are pending approval right now?", null, null);

        assertThat(response.data()).hasSize(1);
        assertThat(response.data().getFirst().status()).isEqualTo(InvoiceStatus.PENDING_APPROVAL);
        assertThat(response.answer()).contains("3 invoices");
        assertThat(response.answer()).contains("Pending Approval");
        assertThat(response.answer()).doesNotContain("Approved");
        assertThat(response.answer()).doesNotContain("Failed");
    }

    @Test
    void parsesNaturalLanguageDateRangesFromVoiceQueries() {
        when(analyticsService.getDashboard(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 5)))
                .thenReturn(new AnalyticsService.DashboardSummaryView(
                        LocalDate.of(2026, 12, 1),
                        LocalDate.of(2026, 12, 5),
                        2,
                        List.of(new InvoiceFacade.StatusAggregate(InvoiceStatus.APPROVED, "INR", 2, new BigDecimal("500.00")))
                ));

        AiAssistantService.AssistantResponse response =
                assistantService.answerQuestion("Show approved invoices from Dec 1, 2026 to Dec 5, 2026", null, null);

        assertThat(response.appliedFromDate()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(response.appliedToDate()).isEqualTo(LocalDate.of(2026, 12, 5));
        assertThat(response.answer()).contains("2 invoices");
    }

    @Test
    void handlesSmallTalkWithoutDatabaseOrLlmCalls() {
        AiAssistantService.AssistantResponse greeting =
                assistantService.answerQuestion("What are you listening?", null, null);
        AiAssistantService.AssistantResponse howAreYou =
                assistantService.answerQuestion("How are you?", null, null);
        AiAssistantService.AssistantResponse thanks =
                assistantService.answerQuestion("Thank you!", null, null);

        assertThat(greeting.data()).isEmpty();
        assertThat(greeting.answer()).contains("I'm listening!");
        assertThat(greeting.toolsUsed()).containsExactly("intent.smallTalk");

        assertThat(howAreYou.data()).isEmpty();
        assertThat(howAreYou.answer()).contains("doing great");

        assertThat(thanks.data()).isEmpty();
        assertThat(thanks.answer()).contains("welcome");

        verifyNoInteractions(analyticsService);
    }

    @Test
    void handlesUncertainOrNoiseInputWithoutDatabaseOrLlmCalls() {
        AiAssistantService.AssistantResponse dunno =
                assistantService.answerQuestion("I don't know", null, null);
        AiAssistantService.AssistantResponse filler =
                assistantService.answerQuestion("um", null, null);

        assertThat(dunno.data()).isEmpty();
        assertThat(dunno.toolsUsed()).containsExactly("intent.clarify");
        assertThat(dunno.answer()).contains("How many invoices are pending approval?");

        assertThat(filler.data()).isEmpty();
        assertThat(filler.toolsUsed()).containsExactly("intent.clarify");

        verifyNoInteractions(analyticsService);
    }

    @Test
    void handlesOffTopicQuestionsWithGuardrailWhenLlmDisabled() {
        AiAssistantService.AssistantResponse pureOffTopic =
                assistantService.answerQuestion("Tell me a joke about cats", null, null);

        assertThat(pureOffTopic.data()).isEmpty();
        assertThat(pureOffTopic.toolsUsed()).containsExactly("intent.guardrail");
        assertThat(pureOffTopic.answer()).contains("InvoiceIQ Accounts Payable agent");
        verifyNoInteractions(analyticsService);
    }

    @Test
    void answersMultiMonthInvestmentSummaryWithCurrencyGrandTotals() {
        LocalDate expectedTo = LocalDate.now(java.time.ZoneOffset.UTC);
        LocalDate expectedFrom = expectedTo.minusMonths(3);
        when(analyticsService.getDashboard(expectedFrom, expectedTo)).thenReturn(new AnalyticsService.DashboardSummaryView(
                expectedFrom,
                expectedTo,
                9,
                List.of(
                        new InvoiceFacade.StatusAggregate(InvoiceStatus.APPROVED, "INR", 4, new BigDecimal("980.00")),
                        new InvoiceFacade.StatusAggregate(InvoiceStatus.NEEDS_REVIEW, "INR", 2, new BigDecimal("100.00")),
                        new InvoiceFacade.StatusAggregate(InvoiceStatus.APPROVED, "USD", 3, new BigDecimal("19662.50"))
                )
        ));

        AiAssistantService.AssistantResponse response = assistantService.answerQuestion(
                "based on last 3 month invoiced give me summary like how much investment was done",
                null,
                null
        );

        assertThat(response.appliedFromDate()).isEqualTo(expectedFrom);
        assertThat(response.appliedToDate()).isEqualTo(expectedTo);
        assertThat(response.answer()).contains("9 invoices");
        assertThat(response.answer()).contains("**INR**");
        assertThat(response.answer()).contains("INR 1,080.00");
        assertThat(response.answer()).contains("**USD**");
        assertThat(response.answer()).contains("USD 19,662.50");
    }

    @Test
    void computesImpactPercentageForCancelledAndInvalidInvoices() {
        when(analyticsService.getDashboard(any(), any())).thenReturn(new AnalyticsService.DashboardSummaryView(
                LocalDate.of(2025, 12, 8),
                LocalDate.of(2026, 12, 8),
                10,
                List.of(
                        new InvoiceFacade.StatusAggregate(InvoiceStatus.APPROVED, "INR", 7, new BigDecimal("7000.00")),
                        new InvoiceFacade.StatusAggregate(InvoiceStatus.CANCELLED, "INR", 2, new BigDecimal("500.00")),
                        new InvoiceFacade.StatusAggregate(InvoiceStatus.FAILED, "INR", 1, new BigDecimal("250.00"))
                )
        ));

        AiAssistantService.AssistantResponse response = assistantService.answerQuestion(
                "Based on last 1 year cancelled or invalid invoice how it affected?",
                null,
                null
        );

        assertThat(response.answer()).contains("3 invoices of 10 invoices (30.0%)");
        assertThat(response.answer()).contains("INR 750.00");
        assertThat(response.answer()).contains("INR 7,000.00");
    }

    @Test
    void computesHistoricalMonthlyRunRateAndClarifiesPayablesVsSales() {
        LocalDate to = LocalDate.now(java.time.ZoneOffset.UTC);
        LocalDate from = to.minusYears(1);
        when(analyticsService.getDashboard(from, to)).thenReturn(new AnalyticsService.DashboardSummaryView(
                from,
                to,
                12,
                List.of(new InvoiceFacade.StatusAggregate(InvoiceStatus.APPROVED, "INR", 12, new BigDecimal("12000.00")))
        ));

        AiAssistantService.AssistantResponse response = assistantService.answerQuestion(
                "Based on last 1 year sales can we predict future?",
                null,
                null
        );

        assertThat(response.answer()).contains("vendor payables (spend)");
        assertThat(response.answer()).contains("Estimated monthly AP spend:");
        assertThat(response.answer()).contains("INR 1,000.00/month");
    }

    @Test
    void reportsNoInvoicesWhenEmpty() {
        when(analyticsService.getDashboard(any(), any())).thenReturn(new AnalyticsService.DashboardSummaryView(
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 5),
                0,
                List.of()
        ));

        AiAssistantService.AssistantResponse response =
                assistantService.answerQuestion("How many invoices do we have?", null, null);

        assertThat(response.answer()).contains("No invoices were found");
        assertThat(response.data()).isEmpty();
    }
}
