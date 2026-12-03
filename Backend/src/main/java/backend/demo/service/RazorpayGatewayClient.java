package backend.demo.service;

import java.util.List;
import java.util.Map;

public interface RazorpayGatewayClient {

    record RazorpayOrderData(
            String id,
            long amount,
            String currency,
            String receipt,
            String status
    ) {}

    record RazorpayPlanData(
            String id,
            String period,
            int interval,
            long amount,
            String currency
    ) {}

    record RazorpaySubscriptionData(
            String id,
            String planId,
            String status,
            Long currentStartEpochSeconds,
            Long currentEndEpochSeconds,
            Long chargeAtEpochSeconds,
            Long endedAtEpochSeconds,
            String shortUrl
    ) {}

    record RazorpayPaymentData(
            String id,
            String orderId,
            String subscriptionId,
            String invoiceId,
            long amount,
            String currency,
            String status,
            String method,
            String errorDescription,
            boolean captured
    ) {}

    record RazorpayRefundData(
            String id,
            String paymentId,
            long amount,
            String currency,
            String status
    ) {}

    RazorpayOrderData createOrder(long amountPaise, String currency, String receipt, Map<String, String> notes);

    RazorpayPlanData createPlan(String period, int interval, String name, String description, long amountPaise, String currency);

    RazorpaySubscriptionData createSubscription(String razorpayPlanId, int totalCount, Map<String, String> notes);

    RazorpayPaymentData fetchPayment(String razorpayPaymentId);

    RazorpayOrderData fetchOrder(String razorpayOrderId);

    List<RazorpayPaymentData> fetchOrderPayments(String razorpayOrderId);

    RazorpaySubscriptionData fetchSubscription(String razorpaySubscriptionId);

    RazorpaySubscriptionData updateSubscription(String razorpaySubscriptionId, String razorpayPlanId, boolean scheduleAtCycleEnd);

    RazorpaySubscriptionData cancelSubscription(String razorpaySubscriptionId, boolean cancelAtCycleEnd);

    RazorpayRefundData refundPayment(String razorpayPaymentId, Long amountPaise, Map<String, String> notes);

    RazorpayRefundData fetchRefund(String razorpayRefundId);
}
