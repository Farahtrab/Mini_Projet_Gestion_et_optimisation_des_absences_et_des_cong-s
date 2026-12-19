package tn.enetcom.gestionabsences.service.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.Employe;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;

@Service
public class EmailNotificationService {

    private static final Logger log = LoggerFactory.getLogger(EmailNotificationService.class);
    private static final String FROM_ADDRESS = "noreply@gestion-absences.local";

    private final JavaMailSender mailSender;

    @Autowired
    public EmailNotificationService(ObjectProvider<JavaMailSender> mailSenderProvider) {
        this.mailSender = mailSenderProvider.getIfAvailable();
    }

    public EmailNotificationService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    /**
     * Envoie un e-mail de notification via MailHog (localhost:1025) lors d'une décision.
     * N'interrompt pas la transaction si le serveur SMTP est indisponible.
     */
    public void notifierDecision(Demande demande, StatutDemande decision, String commentaire) {
        if (mailSender == null || demande == null || demande.getEmploye() == null) {
            return;
        }
        String destinataire = demande.getEmploye().getEmail();
        if (destinataire == null || destinataire.isBlank()) {
            return;
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(FROM_ADDRESS);
        message.setTo(destinataire);
        message.setSubject("Décision sur votre demande d'absence " + demande.getReference() + " : " + decision.name());
        message.setText(construireCorps(demande, decision, commentaire));

        envoyer(message, destinataire);
    }

    /** Prévient le manager qu'un membre de son équipe a annulé un congé approuvé (scénario 7). */
    public void notifierAnnulation(Demande demande, Employe manager) {
        if (mailSender == null || demande == null || demande.getEmploye() == null || manager == null) {
            return;
        }
        String destinataire = manager.getEmail();
        if (destinataire == null || destinataire.isBlank()) {
            return;
        }
        String demandeur = demande.getEmploye().getPrenom() + " " + demande.getEmploye().getNom();

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(FROM_ADDRESS);
        message.setTo(destinataire);
        message.setSubject("Annulation de la demande d'absence " + demande.getReference() + " de " + demandeur);
        message.setText("Bonjour " + manager.getPrenom() + ",\n\n"
                + demandeur + " a annulé sa demande " + demande.getReference()
                + " du " + demande.getDateDebut() + " au " + demande.getDateFin() + ".\n"
                + "La période est de nouveau disponible pour l'équipe.\n"
                + "\nCordialement,\nGestion des Absences");

        envoyer(message, destinataire);
    }

    private void envoyer(SimpleMailMessage message, String destinataire) {
        try {
            mailSender.send(message);
        } catch (MailException ex) {
            log.warn("Envoi e-mail MailHog ignoré pour {} : {}", destinataire, ex.getMessage());
        }
    }

    private String construireCorps(Demande demande, StatutDemande decision, String commentaire) {
        StringBuilder sb = new StringBuilder();
        sb.append("Bonjour ").append(demande.getEmploye().getPrenom()).append(",\n\n");
        sb.append("Votre demande ").append(demande.getReference())
          .append(" du ").append(demande.getDateDebut())
          .append(" au ").append(demande.getDateFin())
          .append(" a été traitée avec le statut : ").append(decision.name()).append(".\n");
        if (commentaire != null && !commentaire.isBlank()) {
            sb.append("Commentaire : ").append(commentaire).append("\n");
        }
        sb.append("\nCordialement,\nGestion des Absences");
        return sb.toString();
    }
}
