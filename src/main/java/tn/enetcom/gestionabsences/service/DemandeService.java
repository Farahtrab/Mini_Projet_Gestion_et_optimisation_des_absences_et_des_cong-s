package tn.enetcom.gestionabsences.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.Employe;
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

    // Enregistrer une demande avec vérification de l'employé
    public Demande ajouterDemande(Demande demande) {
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
}

