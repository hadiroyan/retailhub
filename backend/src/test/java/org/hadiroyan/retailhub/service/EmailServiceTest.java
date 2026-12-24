package org.hadiroyan.retailhub.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import io.quarkus.mailer.Mail;
import io.quarkus.mailer.Mailer;

@ExtendWith(MockitoExtension.class)
class EmailServiceTest {

    @Mock
    Mailer mailer;

    @InjectMocks
    EmailService emailService;

    @Test
    void should_send_verification_email_with_name_and_otp() {
        emailService.sendVerificationEmail("user@mail.com", "Budi", "123456");

        ArgumentCaptor<Mail> mail = ArgumentCaptor.forClass(Mail.class);
        verify(mailer).send(mail.capture());
        assertEquals(List.of("user@mail.com"), mail.getValue().getTo());
        assertTrue(mail.getValue().getText().contains("Budi"));
        assertTrue(mail.getValue().getText().contains("123456"));
    }

    @Test
    void should_not_fail_caller_when_mail_server_is_down() {
        doThrow(new RuntimeException("SMTP down")).when(mailer).send(any(Mail.class));

        assertDoesNotThrow(() -> emailService.sendVerificationEmail("user@mail.com", "Budi", "123456"));
    }
}
