package backend.demo.service;

import backend.demo.config.RazorpayProperties;
import backend.demo.dto.PaymentDtos.ReconciliationSummaryResponse;
import backend.demo.entity.PaymentTransaction;
import backend.demo.entity.RefundRecord;
import backend.demo.repository.PaymentTransactionRepository;
import backend.demo.repository.RefundRecordRepository;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class PaymentReconciliationService {

    private static final Logger log = LoggerFactory.getLogger(PaymentReconciliationService.class);

    private static final List<String> OPEN_TX_STATUSES = List.of(
            PaymentService.STATUS_CREATED,
            PaymentService.STATUS_PENDING,
            PaymentService.STATUS_PROCESSING,
            PaymentService.STATUS_AUTHORIZED
    );

    private final RazorpayProperties properties;
    private final PaymentTransactionRepository paymentRepo;
    private final RefundRecordRepository refundRepo;
    private final PaymentService paymentService;

    public PaymentReconciliationService(
            RazorpayProperties properties,
            PaymentTransactionRepository paymentRepo,
            RefundRecordRepository refundRepo,
            PaymentService paymentService) {
        this.properties = properties;
        this.paymentRepo = paymentRepo;
        this.refundRepo = refundRepo;
        this.paymentService = paymentService;
    }

    @Scheduled(
        fixedDelayString = "${app.razorpay.reconciliation-interval-ms:60000}",
        initialDelayString = "${app.razorpay.reconciliation-initial-delay-ms:30000}"
    )
    public void runScheduledReconciliation() {
        if (!properties.isConfigured() || !properties.isReconciliationEnabled()) {
            return;
        }
        reconcileAllPending();
    }

    public ReconciliationSummaryResponse reconcileAllPending() {
        int scanned = 0;
        int captured = 0;
        int failed = 0;
        int expired = 0;
        int reconciledRefunds = 0;
        int expiredSubs = 0;

        if (properties.isConfigured()) {
            List<PaymentTransaction> openTx = paymentRepo.findByStatusInOrderByCreatedAtAsc(OPEN_TX_STATUSES);
            for (PaymentTransaction candidate : openTx) {
                scanned++;
                String beforeStatus = candidate.getStatus();
                try {
                    PaymentTransaction updated = paymentService.reconcileSingleTransaction(candidate.getId(), true);
                    String afterStatus = updated.getStatus();
                    if (!beforeStatus.equalsIgnoreCase(afterStatus)) {
                        if (PaymentService.STATUS_CAPTURED.equalsIgnoreCase(afterStatus)) {
                            captured++;
                        } else if (PaymentService.STATUS_FAILED.equalsIgnoreCase(afterStatus)) {
                            if (updated.getFailureReason() != null
                                    && updated.getFailureReason().contains("expired")) {
                                expired++;
                            } else {
                                failed++;
                            }
                        }
                    }
                } catch (Exception ex) {
                    log.warn("Reconciliation failed for transaction {}: {}", candidate.getId(), ex.getMessage());
                }
            }

            List<RefundRecord> pendingRefunds = refundRepo.findByStatusInOrderByCreatedAtAsc(List.of("PENDING"));
            for (RefundRecord rf : pendingRefunds) {
                try {
                    RefundRecord updated = paymentService.reconcilePendingRefundRecord(rf.getId());
                    if (updated != null && !"PENDING".equalsIgnoreCase(updated.getStatus())) {
                        reconciledRefunds++;
                    }
                } catch (Exception ex) {
                    log.warn("Refund reconciliation failed for {}: {}", rf.getId(), ex.getMessage());
                }
            }
        }

        try {
            expiredSubs = paymentService.expireGraceAndCancelledSubscriptions();
        } catch (Exception ex) {
            log.warn("Subscription expiry reconciliation failed: {}", ex.getMessage());
        }

        return new ReconciliationSummaryResponse(
                scanned, captured, failed, expired, reconciledRefunds, expiredSubs, Instant.now());
    }
}
