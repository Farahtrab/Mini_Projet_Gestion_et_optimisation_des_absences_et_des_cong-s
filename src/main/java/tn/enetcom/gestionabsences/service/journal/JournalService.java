package tn.enetcom.gestionabsences.service.journal;

import java.time.LocalDateTime;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import tn.enetcom.gestionabsences.entity.JournalAction;
import tn.enetcom.gestionabsences.entity.enums.TypeAction;
import tn.enetcom.gestionabsences.repository.JournalActionRepository;

@Service
public class JournalService {

    private static final Logger LOG = LoggerFactory.getLogger(JournalService.class);

    /** Début du détail d'une demande refusée par une règle de gestion, avant tout enregistrement. */
    public static final String REFUS_A_LA_SAISIE = "Refus à la saisie : ";

    private final JournalActionRepository repository;

    public JournalService(JournalActionRepository repository) {
        this.repository = repository;
    }

    /**
     * Enregistre une action : qui (auteur), quoi (action), pour quel employé, quelle demande.
     * Une erreur d'écriture est enregistrée dans les journaux sans bloquer l'action principale.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void tracer(String auteurEmail, TypeAction action, String employeEmail, Long demandeId, String detail) {
        try {
            JournalAction ligne = new JournalAction();
            ligne.setDateAction(LocalDateTime.now());
            ligne.setAuteurEmail(auteurEmail);
            ligne.setAction(action);
            ligne.setEmployeEmail(employeEmail);
            ligne.setDemandeId(demandeId);
            ligne.setDetail(detail != null && detail.length() > 500 ? detail.substring(0, 500) : detail);
            repository.save(ligne);
        } catch (RuntimeException e) {
            LOG.error("Échec de l'écriture dans le journal ({} pour {}) : {}", action, employeEmail, e.getMessage());
        }
    }

    /** Nombre de demandes refusées à la saisie pour ces employés (conflits des statistiques). */
    @Transactional(readOnly = true)
    public int refusALaSaisie(List<String> emails) {
        return (int) repository.countByActionAndDetailStartingWithAndEmployeEmailIn(
                TypeAction.REFUS, REFUS_A_LA_SAISIE, emails);
    }

    /** Écran RH : tout le journal, ou filtré par employé et/ou par type d'action. */
    @Transactional(readOnly = true)
    public List<JournalAction> consulter(String employeEmail, TypeAction action) {
        boolean parEmploye = employeEmail != null && !employeEmail.isBlank();
        if (parEmploye && action != null) {
            return repository.findByEmployeEmailIgnoreCaseAndActionOrderByDateActionDescIdDesc(employeEmail.trim(), action);
        }
        if (parEmploye) {
            return repository.findByEmployeEmailIgnoreCaseOrderByDateActionDescIdDesc(employeEmail.trim());
        }
        if (action != null) {
            return repository.findByActionOrderByDateActionDescIdDesc(action);
        }
        return repository.findAllByOrderByDateActionDescIdDesc();
    }
}