package tn.enetcom.gestionabsences.service.notification;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.Employe;

class EmailNotificationServiceTest {

    @Test
    void notifierAnnulation_envoieLeMailAuManager() {
        JavaMailSender mailSender = mock(JavaMailSender.class);

        Employe nadia = new Employe();
        nadia.setPrenom("Nadia");
        nadia.setEmail("nadia.manager@entreprise.tn");

        Employe lea = new Employe();
        lea.setPrenom("Léa");
        lea.setNom("Martin");
        lea.setEmail("lea.martin@entreprise.tn");

        Demande demande = new Demande();
        demande.setReference("DEM-2027-S2-1");
        demande.setEmploye(lea);
        demande.setDateDebut(LocalDate.of(2027, 8, 9));
        demande.setDateFin(LocalDate.of(2027, 8, 13));

        new EmailNotificationService(mailSender).notifierAnnulation(demande, nadia);

        ArgumentCaptor<SimpleMailMessage> envoye = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(envoye.capture());
        assertArrayEquals(new String[] {"nadia.manager@entreprise.tn"}, envoye.getValue().getTo());
        assertTrue(envoye.getValue().getSubject().contains("DEM-2027-S2-1"));
        assertTrue(envoye.getValue().getText().contains("Léa Martin a annulé"));
    }
}
