package tn.enetcom.gestionabsences.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.Employe;
import tn.enetcom.gestionabsences.entity.JournalAction;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;
import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;
import tn.enetcom.gestionabsences.repository.DemandeRepository;
import tn.enetcom.gestionabsences.repository.EmployeRepository;
import tn.enetcom.gestionabsences.repository.JournalActionRepository;
import tn.enetcom.gestionabsences.service.notification.EmailNotificationService;

@Service
@Transactional
public class DemandeService {

    private final DemandeRepository demandeRepository;
    private final EmployeRepository employeRepository;
    private final RegleValidationService validationService;
    private final JournalActionRepository journalActionRepository;
    private final EmailNotificationService emailNotificationService;

    public DemandeService(DemandeRepository demandeRepository, EmployeRepository employeRepository) {
        this(demandeRepository, employeRepository, null, null, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public DemandeService(DemandeRepository demandeRepository, EmployeRepository employeRepository,
            RegleValidationService validationService, JournalActionRepository journalActionRepository,
            EmailNotificationService emailNotificationService) {
        this.demandeRepository = demandeRepository;
        this.employeRepository = employeRepository;
        this.validationService = validationService;
        this.journalActionRepository = journalActionRepository;
        this.emailNotificationService = emailNotificationService;
    }

    // Consulter toutes les demandes
    @Transactional(readOnly = true)
    public List<Demande> getAllDemandes() {
        return demandeRepository.findAll();
    }

    // Trouver une demande par son id
    @Transactional(readOnly = true)
    public Demande getDemandeById(Long id) {
        return demandeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Demande introuvable : " + id));
    }

    // Consulter les demandes d'un employé spécifique (Écran "Mes demandes")
    @Transactional(readOnly = true)
    public List<Demande> getDemandesByEmploye(Long employeId) {
        return demandeRepository.findByEmployeId(employeId);
    }

    // Enregistrer une demande avec toutes les validations de gestion
    public Demande ajouterDemande(Demande demande) {
        // RG-03 : Contrôle obligatoire du justificatif
        validerJustificatif(demande);

        // Barrière Employé : Vérification de l'employé
        if (demande.getEmploye() == null || demande.getEmploye().getId() == null) {
            throw new IllegalArgumentException("L'employé est obligatoire pour enregistrer une demande.");
        }
        Long employeId = demande.getEmploye().getId();
        Employe employeExistant = employeRepository.findById(employeId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Employé ID " + employeId + " introuvable dans la base de données. " +
                                "Veuillez exécuter le script sql/data-scenario1.sql dans MySQL pour insérer les employés de test."));
        demande.setEmploye(employeExistant);

        // RG-08 : Contrôle du non-chevauchement des dates
        validerNonChevauchement(demande);

        // RG-02 : Règle du délai de prévenance (7 jours pour les congés payés)
        if (demande.getType() == TypeAbsence.CONGE_PAYE && demande.getDateDebut() != null) {
            if (demande.getDateDebut().isBefore(LocalDate.now().plusDays(7))) {
                throw new IllegalArgumentException("Le délai de prévenance pour un congé payé est de 7 jours minimum.");
            }
        }

        // RG-07 : Durée maximale consécutive (15 jours ouvrés pour un congé payé)
        if (demande.getType() == TypeAbsence.CONGE_PAYE && demande.getDuree() != null) {
            if (demande.getDuree().compareTo(BigDecimal.valueOf(15)) > 0) {
                throw new IllegalArgumentException(
                        "La durée consécutive maximale pour un congé payé est de 15 jours ouvrés.");
            }
        }

        // RG-05 : Vérification du solde disponible (uniquement pour un congé payé)
        if (demande.getType() == TypeAbsence.CONGE_PAYE
                && demande.getEmploye().getSoldeConge() != null
                && demande.getDuree() != null) {

            if (demande.getDuree().compareTo(demande.getEmploye().getSoldeConge()) > 0) {
                throw new IllegalArgumentException(
                        "Solde insuffisant : vous disposez de " + demande.getEmploye().getSoldeConge() +
                                " jours, durée demandée : " + demande.getDuree() + " jours.");
            }
        }

        return demandeRepository.save(demande);
    }

    // RG-06 : Annuler une demande (Scénario 2 : Karim annule sa demande)
    public Demande annulerDemande(Long id) {
        Demande demande = getDemandeById(id);

        if (demande.getStatut() == StatutDemande.ANNULEE) {
            throw new IllegalArgumentException("La demande est déjà annulée.");
        }
        if (demande.getStatut() == StatutDemande.REFUSEE) {
            throw new IllegalArgumentException("Une demande refusée ne peut pas être annulée.");
        }

        boolean etaitApprouvee = demande.getStatut() == StatutDemande.APPROUVEE;

        // RG-06 : Rétablissement du solde si la demande était approuvée
        if (etaitApprouvee
                && demande.getType() == TypeAbsence.CONGE_PAYE
                && demande.getDuree() != null
                && demande.getEmploye() != null) {
            Employe employe = demande.getEmploye();
            employe.setSoldeConge(employe.getSoldeConge().add(demande.getDuree()));
            employeRepository.save(employe);
        }
        demande.setStatut(StatutDemande.ANNULEE);
        Demande annulee = demandeRepository.save(demande);
        journaliserAnnulation(demande, etaitApprouvee);
        if (etaitApprouvee) {
            prevenirManagers(demande);
        }
        return annulee;
    }

    private void journaliserAnnulation(Demande demande, boolean etaitApprouvee) {
        if (journalActionRepository == null) {
            return;
        }
        Employe employe = demande.getEmploye();
        journalActionRepository.save(new JournalAction(
                LocalDateTime.now(),
                employe == null ? "EMPLOYE" : employe.getPrenom() + " " + employe.getNom(),
                "ANNULATION_CONGE",
                demande.getReference(),
                etaitApprouvee ? "Annulation d'une demande approuvée (RG-06)" : "Annulation d'une demande en attente"));
    }

    // Scénario 7 : prévenir le ou les managers de l'équipe (sauf l'auteur de la demande)
    private void prevenirManagers(Demande demande) {
        Employe auteur = demande.getEmploye();
        if (emailNotificationService == null || auteur == null || auteur.getEquipe() == null) {
            return;
        }
        for (Employe membre : employeRepository.findByEquipeIdAndActifTrue(auteur.getEquipe().getId())) {
            if (membre.isManager() && !membre.getId().equals(auteur.getId())) {
                emailNotificationService.notifierAnnulation(demande, membre);
            }
        }
    }

    // RG-05 & RG-10 : Approbation de la demande et décompte du solde
    public Demande approuverDemande(Long id, Long validateurId) {
        return approuverDemande(id, validateurId, false);

    }

    public Demande approuverDemande(Long id) {
        return approuverDemande(id, null);
    }

    // Approbation avec gestion de la confirmation du sous-effectif
    public Demande approuverDemande(Long id, Long validateurId, boolean confirmationSousEffectif) {
        Demande demande = getDemandeById(id);

        // RG-11 : Séparation hiérarchique
        if (validateurId != null && demande.getEmploye() != null
                && validateurId.equals(demande.getEmploye().getId())) {
            throw new IllegalArgumentException(
                    "RG-11 : Un manager ne peut pas valider ou approuver sa propre demande.");
        }

        if (demande.getStatut() == StatutDemande.ANNULEE) {
            throw new IllegalArgumentException("Une demande annulée ne peut pas être approuvée.");
        }

        // RG-10 : Vérification du droit de validation
        if (validateurId != null && validationService != null) {
            Employe validateur = employeRepository.findById(validateurId)
                    .orElseThrow(() -> new IllegalArgumentException("Validateur introuvable : " + validateurId));
            validationService.verifierDroitValidation(validateur, demande);
        }

        // RG-09 & Scénario 3 : Contrôle du sous-effectif et confirmation du manager
        if (validationService != null) {
            List<LocalDate> joursCritiques = validationService.calculerJoursSousEffectif(demande);
            if (!joursCritiques.isEmpty() && !confirmationSousEffectif) {
                throw new IllegalArgumentException(
                        "RG-09 : Sous-effectif détecté sur " + joursCritiques.size()
                                + " jour(s). Confirmation explicite du manager requise.");
            }
        }

        // Mettre à jour le statut et la date de décision
        demande.setStatut(StatutDemande.APPROUVEE);
        demande.setDateDecision(LocalDateTime.now());

        // Décompter du solde uniquement si c'est un congé payé
        if (demande.getType() == TypeAbsence.CONGE_PAYE && demande.getDuree() != null) {
            Employe employe = demande.getEmploye();
            BigDecimal nouveauSolde = employe.getSoldeConge().subtract(demande.getDuree());
            employe.setSoldeConge(nouveauSolde);
            employeRepository.save(employe);
        }

        return demandeRepository.save(demande);
    }

    // RG-04 & RG-10 : Refus de la demande avec motif
    public Demande refuserDemande(Long id, Long validateurId, String commentaire) {
        Demande demande = getDemandeById(id);

        if (demande.getStatut() == StatutDemande.ANNULEE) {
            throw new IllegalArgumentException("Une demande annulée ne peut pas être refusée.");
        }
        // RG-11 : Séparation hiérarchique (un manager ne peut pas approuver sa propre
        // demande)
        if (validateurId != null && demande.getEmploye() != null
                && validateurId.equals(demande.getEmploye().getId())) {
            throw new IllegalArgumentException(
                    "RG-11 : Un manager ne peut pas valider ou approuver sa propre demande.");
        }

        // RG-10 : Vérification du droit de validation
        if (validateurId != null && validationService != null) {
            Employe validateur = employeRepository.findById(validateurId)
                    .orElseThrow(() -> new IllegalArgumentException("Validateur introuvable : " + validateurId));
            validationService.verifierDroitValidation(validateur, demande);
        }

        demande.setStatut(StatutDemande.REFUSEE);
        demande.setDateDecision(LocalDateTime.now());
        demande.setCommentaireDecision(commentaire);

        return demandeRepository.save(demande);
    }

    public Demande refuserDemande(Long id, String commentaire) {
        return refuserDemande(id, null, commentaire);
    }

    // RG-03 : Contrôle obligatoire du justificatif (Scénario 4)
    private void validerJustificatif(Demande demande) {
        if (demande.getType() == null) {
            throw new IllegalArgumentException("Le type d'absence est obligatoire.");
        }

        boolean justificatifRequis = demande.getType() == TypeAbsence.MALADIE
                || demande.getType() == TypeAbsence.CONGE_NAISSANCE
                || demande.getType() == TypeAbsence.CONGE_DECES;

        if (justificatifRequis) {
            boolean caseCochee = Boolean.TRUE.equals(demande.getJustificatifFourni());
            boolean referenceSaisie = demande.getReferenceJustificatif() != null
                    && !demande.getReferenceJustificatif().trim().isEmpty();

            if (!caseCochee || !referenceSaisie) {
                throw new IllegalArgumentException(
                        "Un justificatif est obligatoire pour ce type d'absence (case cochée et référence renseignée).");
            }
        }
    }

    // RG-08 : Contrôle du non-chevauchement des demandes pour un même employé
    private void validerNonChevauchement(Demande demande) {
        if (demande.getDateDebut() == null || demande.getDateFin() == null) {
            return;
        }

        List<Demande> actives = demandeRepository.findByEmployeIdAndStatutIn(
                demande.getEmploye().getId(),
                List.of(StatutDemande.EN_ATTENTE, StatutDemande.APPROUVEE));

        for (Demande existante : actives) {
            // Si c'est la meme demande en cours de modification, on l'ignore
            if (demande.getId() != null && demande.getId().equals(existante.getId())) {// si les 2 ont le meme id donc
                                                                                       // c'ets la meme demende =>
                                                                                       // continue
                continue;
            }
            // Vérifier si les deux périodes se croisent: pas de chevauchementen 2 cas
            // seulement :
            // Si La nouvelle se termine avant que l'ancienne ne commence 
            // Si La nouvelle commence après que l'ancienne se termine
            boolean chevauchement = !demande.getDateFin().isBefore(existante.getDateDebut())
                    && !demande.getDateDebut().isAfter(existante.getDateFin());

            if (chevauchement) {
                throw new IllegalArgumentException(
                        "RG-08 : Période en chevauchement avec une autre demande déjà enregistrée (du "
                                + existante.getDateDebut() + " au " + existante.getDateFin() + ").");
            }
        }
    }
}
