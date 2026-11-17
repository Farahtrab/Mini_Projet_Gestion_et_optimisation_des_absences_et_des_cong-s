package tn.enetcom.gestionabsences.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.repository.DemandeRepository;

@Service
@Transactional
public class DemandeService {

    private final DemandeRepository demandeRepository;

    public DemandeService(DemandeRepository demandeRepository) {
        this.demandeRepository = demandeRepository;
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

    // Enregistrer une demande simple
    public Demande ajouterDemande(Demande demande) {
        return demandeRepository.save(demande);
    }
}
