package com.capilo.common;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

/**
 * Spec 003 — US5, RF-18: in the test profile (capilo.phone-messages.mock=true, no Twilio
 * credentials) nothing is sent. Without credentials a real send throws Unavailable, so a call that
 * returns normally proves no request to Twilio was attempted.
 */
@QuarkusTest
class PhoneMessengerTest {

    @Inject
    PhoneMessenger messenger;

    @Test
    void firstCodeReportsWhatsAppAndResendReportsSms() {
        assertEquals(PhoneMessenger.Channel.WHATSAPP, messenger.send("8095550000", "123456", false));
        assertEquals(PhoneMessenger.Channel.SMS, messenger.send("8095550000", "654321", true));
    }
}
