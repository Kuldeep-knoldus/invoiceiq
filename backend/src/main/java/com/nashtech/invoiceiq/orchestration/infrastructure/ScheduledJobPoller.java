package com.nashtech.invoiceiq.orchestration.infrastructure;

import com.nashtech.invoiceiq.orchestration.application.InvoiceProcessingWorker;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@EnableScheduling
@ConditionalOnProperty(name = "invoiceiq.worker.enabled", havingValue = "true")
public class ScheduledJobPoller {

    private final InvoiceProcessingWorker worker;
    private final String workerId = "poller-" + UUID.randomUUID().toString().substring(0, 8);

    public ScheduledJobPoller(InvoiceProcessingWorker worker) {
        this.worker = worker;
    }

    @Scheduled(fixedDelayString = "${invoiceiq.worker.poll-interval-ms:5000}")
    public void poll() {
        while (worker.processNextAvailableJob(workerId)) {
            // Drain available jobs one by one
        }
    }
}
