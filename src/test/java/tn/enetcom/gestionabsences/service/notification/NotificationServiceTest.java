package tn.enetcom.gestionabsences.service.notification;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

/** Reprend EmailNotificationServiceTest (binôme C) sur le service de mail commun (binôme A). */
class NotificationServiceTest {

    @Test
    void demandeAnnulee_envoieLeMailAuManager() {
        JavaMailSender mailSender = mock(JavaMailSender.class);

        new NotificationService(mailSender, "noreply@entreprise.tn").demandeAnnulee("nadia.manager@entreprise.tn",
                "Léa Martin", "Congé payé du 9 août 2027 au 13 août 2027 (4 jour(s))");

        ArgumentCaptor<SimpleMailMessage> envoye = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(envoye.capture());
        assertArrayEquals(new String[] {"nadia.manager@entreprise.tn"}, envoye.getValue().getTo());
        assertTrue(envoye.getValue().getSubject().contains("annulée par Léa Martin"));
        assertTrue(envoye.getValue().getText().contains("9 août 2027"));
    }
}
