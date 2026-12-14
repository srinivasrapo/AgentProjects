package com.quickcommerce.payment;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quickcommerce.common.ApiException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;

@RestController
@Validated
@RequestMapping("/api/v1/payments")
public class PaymentWebhookController {
    private final PaymentWorkflowService payments;
    private final ObjectMapper objectMapper;
    private final String webhookSecret;

    public PaymentWebhookController(PaymentWorkflowService payments, ObjectMapper objectMapper,
                                    @Value("${app.payment.webhook-secret:}") String webhookSecret) {
        this.payments = payments;
        this.objectMapper = objectMapper;
        this.webhookSecret = webhookSecret;
    }

    @PostMapping("/webhook")
    public Payment webhook(@RequestHeader("X-Signature") @NotBlank String signature,
                           @RequestBody @Size(max = 16384) String rawBody) {
        if (webhookSecret.isBlank()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Payment webhook is not configured");
        }
        verifySignature(rawBody, signature);
        WebhookRequest request;
        try {
            request = objectMapper.readValue(rawBody, WebhookRequest.class);
        } catch (JsonProcessingException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid payment webhook payload");
        }
        if (request.paymentId() == null || request.paymentId().isBlank()
                || request.transactionId() == null || request.transactionId().isBlank()
                || request.result() == null || request.result().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Payment webhook is missing required fields");
        }
        if (request.paymentId().length() > 36 || request.transactionId().length() > 120) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Payment webhook field exceeds the supported length");
        }
        String result = request.result().toUpperCase();
        if (!result.equals("SUCCESS") && !result.equals("FAILED")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Payment result must be SUCCESS or FAILED");
        }
        return payments.process(request.paymentId(), request.transactionId(), result);
    }

    private void verifySignature(String body, String providedHex) {
        byte[] provided;
        try {
            provided = HexFormat.of().parseHex(providedHex);
        } catch (IllegalArgumentException exception) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid payment webhook signature");
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(webhookSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] expected = mac.doFinal(body.getBytes(StandardCharsets.UTF_8));
            if (!MessageDigest.isEqual(expected, provided)) {
                throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid payment webhook signature");
            }
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("HMAC-SHA256 is unavailable", exception);
        }
    }

    public record WebhookRequest(
            String paymentId,
            String transactionId,
            String result) {
    }
}
