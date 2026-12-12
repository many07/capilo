package com.capilo.common;

import jakarta.enterprise.context.ApplicationScoped;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

/**
 * Sends a code to a Dominican phone through the Twilio Messages API (spec 003, research §1):
 * WhatsApp (approved template) first and SMS if that fails at once; resends go straight to SMS.
 * In dev and test ({@code capilo.phone-messages.mock=true}) nothing leaves the app and the code is
 * written to the log. Credentials come only from environment variables (Principle V).
 */
@ApplicationScoped
public class PhoneMessenger {

    public enum Channel {
        WHATSAPP, SMS
    }

    static final String SEND_FAILED = "No pudimos enviar el código. Intenta de nuevo.";

    private static final Logger LOG = Logger.getLogger(PhoneMessenger.class);
    private static final String API = "https://api.twilio.com/2010-04-01/Accounts/%s/Messages.json";

    @ConfigProperty(name = "capilo.phone-messages.mock", defaultValue = "false")
    boolean mock;

    @ConfigProperty(name = "capilo.twilio.account-sid")
    Optional<String> accountSid;

    @ConfigProperty(name = "capilo.twilio.auth-token")
    Optional<String> authToken;

    @ConfigProperty(name = "capilo.twilio.whatsapp-from")
    Optional<String> whatsappFrom;

    @ConfigProperty(name = "capilo.twilio.whatsapp-template-sid")
    Optional<String> whatsappTemplateSid;

    @ConfigProperty(name = "capilo.twilio.sms-from")
    Optional<String> smsFrom;

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    /**
     * Sends the code and returns the channel used. {@code phone} is the normalized 10-digit number.
     *
     * @throws ApiExceptions.Unavailable when no channel could send it or Twilio is not configured
     */
    public Channel send(String phone, String code, boolean resend) {
        if (mock) {
            LOG.infof("[mensaje simulado] Código para %s: %s", phone, code);
            return resend ? Channel.SMS : Channel.WHATSAPP;
        }
        if (accountSid.isEmpty() || authToken.isEmpty()) {
            LOG.error("Twilio is not configured: set the CAPILO_TWILIO_* environment variables.");
            throw new ApiExceptions.Unavailable(SEND_FAILED);
        }
        if (!resend && whatsappFrom.isPresent() && whatsappTemplateSid.isPresent()) {
            try {
                post(Map.of(
                        "To", "whatsapp:+1" + phone,
                        "From", "whatsapp:" + whatsappFrom.get(),
                        "ContentSid", whatsappTemplateSid.get(),
                        "ContentVariables", "{\"1\":\"" + code + "\"}"));
                return Channel.WHATSAPP;
            } catch (RuntimeException e) {
                LOG.warnf("WhatsApp send to %s failed (%s); trying SMS.", phone, e.getMessage());
            }
        }
        if (smsFrom.isEmpty()) {
            LOG.error("CAPILO_TWILIO_SMS_FROM is not set; the code could not be sent.");
            throw new ApiExceptions.Unavailable(SEND_FAILED);
        }
        try {
            post(Map.of(
                    "To", "+1" + phone,
                    "From", smsFrom.get(),
                    "Body", "Tu código de Capilo es " + code + ". Vence en 15 minutos."));
            return Channel.SMS;
        } catch (RuntimeException e) {
            LOG.errorf("SMS send to %s failed: %s", phone, e.getMessage());
            throw new ApiExceptions.Unavailable(SEND_FAILED);
        }
    }

    private void post(Map<String, String> fields) {
        String body = new LinkedHashMap<>(fields).entrySet().stream()
                .map(e -> encode(e.getKey()) + "=" + encode(e.getValue()))
                .collect(Collectors.joining("&"));
        String auth = Base64.getEncoder().encodeToString(
                (accountSid.get() + ":" + authToken.get()).getBytes(StandardCharsets.UTF_8));
        HttpRequest request = HttpRequest.newBuilder(URI.create(String.format(API, accountSid.get())))
                .timeout(Duration.ofSeconds(15))
                .header("Authorization", "Basic " + auth)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> response;
        try {
            response = http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (java.io.IOException e) {
            throw new IllegalStateException("network error: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted", e);
        }
        if (response.statusCode() / 100 != 2) {
            throw new IllegalStateException("HTTP " + response.statusCode() + ": " + response.body());
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
