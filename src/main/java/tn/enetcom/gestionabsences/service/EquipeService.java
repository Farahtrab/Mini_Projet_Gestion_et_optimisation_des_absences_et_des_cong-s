package tn.enetcom.gestionabsences.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tn.enetcom.gestionabsences.entity.Equipe;
import tn.enetcom.gestionabsences.repository.EquipeRepository;

@Service
@Transactional
public class EquipeService {

    private final EquipeRepository equipeRepository;

    public EquipeService(EquipeRepository equipeRepository) {
        this.equipeRepository = equipeRepository;
    }

    @Transactional(readOnly = true)
    public List<Equipe> getAllEquipes() {
        return equipeRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Equipe getEquipeById(Long id) {
        return equipeRepository.findById(id)
                .orElseThrow(() ->
                    new IllegalArgumentException(
                        "Equipe introuvable : " + id
                    )
                );
    }

    public Equipe ajouterEquipe(Equipe equipe) {
        return equipeRepository.save(equipe);
    }

    public Equipe modifierEquipe(Long id, Equipe nouvellesDonnees) {

        Equipe equipe = getEquipeById(id);

        equipe.setNom(nouvellesDonnees.getNom());

        equipe.setEffectifMinimal(
                nouvellesDonnees.getEffectifMinimal()
        );

        return equipeRepository.save(equipe);
    }

    public void supprimerEquipe(Long id) {

        Equipe equipe = getEquipeById(id);

        equipeRepository.delete(equipe);
    }
}