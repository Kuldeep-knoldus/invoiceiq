package com.nashtech.invoiceiq.unit;

import com.nashtech.invoiceiq.invoice.domain.InvoiceStateMachine;
import com.nashtech.invoiceiq.invoice.domain.InvoiceStatus;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InvoiceStateMachineTests {

    @Test
    void allowsExpectedLifecycleTransitionsAndBlocksIllegalOnes() {
        assertThat(InvoiceStateMachine.canTransition(InvoiceStatus.UPLOADED, InvoiceStatus.QUEUED)).isTrue();
        assertThat(InvoiceStateMachine.canTransition(InvoiceStatus.QUEUED, InvoiceStatus.PROCESSING)).isTrue();
        assertThat(InvoiceStateMachine.canTransition(InvoiceStatus.PENDING_APPROVAL, InvoiceStatus.APPROVED)).isTrue();
        assertThat(InvoiceStateMachine.canTransition(InvoiceStatus.FAILED, InvoiceStatus.QUEUED)).isTrue();

        assertThat(InvoiceStateMachine.canTransition(InvoiceStatus.APPROVED, InvoiceStatus.CANCELLED)).isFalse();
        assertThat(InvoiceStateMachine.canTransition(InvoiceStatus.UPLOADED, InvoiceStatus.APPROVED)).isFalse();

        assertThatThrownBy(() -> InvoiceStateMachine.assertCanTransition(InvoiceStatus.APPROVED, InvoiceStatus.CANCELLED))
                .isInstanceOf(IllegalStateException.class);
    }
}
