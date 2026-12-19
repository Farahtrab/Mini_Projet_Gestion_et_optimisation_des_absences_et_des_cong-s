package tn.enetcom.gestionabsences.service.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class NotificationService {

    private static final Logger LOG = LoggerFactory.getLogger(NotificationService.class);

    private final JavaMailSender mailSender;
    private final String expediteur;

    public NotificationService(JavaMailSender mailSender,
                               @Value("${app.mail.from}") String expediteur) {
        this.mailSender = mailSender;
        this.expediteur = expediteur;
    }

    /** Mail au manager : une demande vient d'arriver. */
    public void demandeRecue(String emailManager, String nomEmploye, String description) {
        envoyer(emailManager,
                "Nouvelle demande de " + nomEmploye,
                description + "\n\nMerci de la traiter depuis « Demandes à valider ».");
    }

    /** Mail à l'employé : la décision est prise. */
    public void decisionPrise(String emailEmploye, boolean approuvee, String description, String motif) {
        String sujet = approuvee ? "Votre demande est approuvée" : "Votre demande est refusée";
        String corps = description;
        if (!approuvee && motif != null && !motif.isBlank()) {
            corps += "\nMotif : " + motif;
        }
        envoyer(emailEmploye, sujet, corps);
    }

    /** Mail au manager : une demande approuvée est annulée. */
    public void demandeAnnulee(String emailManager, String nomEmploye, String description) {
        envoyer(emailManager,
                "Demande annulée par " + nomEmploye,
                description);
    }

    private void envoyer(String destinataire, String sujet, String corps) {
        if (destinataire == null || destinataire.isBlank()) {
            LOG.warn("Mail ignoré : pas de destinataire pour « {} »", sujet);
            return;
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(expediteur);
            message.setTo(destinataire);
            message.setSubject(sujet);
            message.setText(corps);
            mailSender.send(message);
        } catch (MailException e) {
            // un mail qui échoue ne doit jamais bloquer le dépôt ou la décision d'une demande
            LOG.error("Échec d'envoi du mail « {} » à {} : {}", sujet, destinataire, e.getMessage());
        }
    }
}