package com.rhconnect.service;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.util.HtmlUtils;


import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Emails : un texte saisi par un utilisateur ne doit jamais devenir du HTML. */
@ExtendWith(MockitoExtension.class)
class EmailServiceTest {

    private static final String PIEGE = "<img src=x>";

    @Mock private JavaMailSender mailSender;
    private EmailService service;

    @BeforeEach
    void setUp() {
        service = new EmailService(mailSender);
        ReflectionTestUtils.setField(service, "fromEmail", "noreply@test.tn");
        ReflectionTestUtils.setField(service, "fromName", "RhConnect");
        when(mailSender.createMimeMessage()).thenAnswer(inv -> new MimeMessage((Session) null));
    }

    @Test
    void les_noms_titres_et_motifs_sont_echappes_dans_les_emails() throws Exception {
        service.sendCompanyWelcomeEmail("a@test.tn", PIEGE);
        service.sendNewApplicationNotification("a@test.tn", PIEGE, "Dev");
        service.sendApplicationStatusUpdateNotification("a@test.tn", "Dev", "REFUSE", PIEGE);
        service.sendVerificationRequestedNotification("a@test.tn", PIEGE);
        service.sendVerificationApprovedNotification("a@test.tn", PIEGE);
        service.sendVerificationRejectedNotification("a@test.tn", "Ali", PIEGE);

        ArgumentCaptor<MimeMessage> envoyes = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender, times(6)).send(envoyes.capture());
        for (MimeMessage message : envoyes.getAllValues()) {
            message.saveChanges();
            String html = html(message);
            assertFalse(html.contains(PIEGE), message.getSubject());
            assertTrue(html.contains(HtmlUtils.htmlEscape(PIEGE)), message.getSubject());
        }
    }

    @Test
    void une_panne_du_serveur_d_email_ne_bloque_pas_l_utilisateur() {
        doThrow(new MailSendException("SMTP indisponible")).when(mailSender).send(any(MimeMessage.class));

        assertDoesNotThrow(() -> service.sendVerificationApprovedNotification("a@test.tn", "Ali"));
    }

    private static String html(jakarta.mail.Part part) throws Exception {
        if (part.getContent() instanceof jakarta.mail.Multipart parts) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < parts.getCount(); i++) sb.append(html(parts.getBodyPart(i)));
            return sb.toString();
        }
        return String.valueOf(part.getContent());
    }
}
