package tn.enetcom.gestionabsences.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.Employe;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;
import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;
import tn.enetcom.gestionabsences.repository.DemandeRepository;
import tn.enetcom.gestionabsences.repository.EmployeRepository;

@Service
@Transactional
public class DemandeService {

    private final DemandeRepository demandeRepository;
    private final EmployeRepository employeRepository;

    public DemandeService(DemandeRepository demandeRepository, EmployeRepository employeRepository) {
        this.demandeRepository = demandeRepository;
        this.employeRepository = employeRepository;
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

    // Enregistrer une demande avec contrôle du justificatif (Tâche M4) et
    // vérification de l'employé
    public Demande ajouterDemande(Demande demande) {
        validerJustificatif(demande);

        if (demande.getEmploye() != null && demande.getEmploye().getId() != null) {
            Long employeId = demande.getEmploye().getId();
            Employe employeExistant = employeRepository.findById(employeId)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Employé ID " + employeId + " introuvable dans la base de données. " +
                                    "Veuillez exécuter le script sql/data-scenario1.sql dans MySQL pour insérer les employés de test."));
            demande.setEmploye(employeExistant);
        }

        return demandeRepository.save(demande);
    }

    // Annuler une demande (Sprint 3 - Scénario 2 : Karim annule sa demande)
    public Demande annulerDemande(Long id) {
        Demande demande = getDemandeById(id);

        if (demande.getStatut() == StatutDemande.ANNULEE) {
            throw new IllegalArgumentException("La demande est déjà annulée.");
        }
        if (demande.getStatut() == StatutDemande.REFUSEE) {
            throw new IllegalArgumentException("Une demande refusée ne peut pas être annulée.");
        }

        // Sprint 3 - Scénario 2 : la demande était EN_ATTENTE.
        // Une demande annulée ne retire rien du solde de l'employé (le solde reste
        // intact).
        demande.setStatut(StatutDemande.ANNULEE);
        return demandeRepository.save(demande);
    }

    // Contrôle obligatoire du justificatif (Scénario 4)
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
}
