package tn.enetcom.gestionabsences.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tn.enetcom.gestionabsences.dto.EquipeDto;
import tn.enetcom.gestionabsences.dto.EquipeRequest;
import tn.enetcom.gestionabsences.entity.Equipe;
import tn.enetcom.gestionabsences.repository.EmployeRepository;
import tn.enetcom.gestionabsences.repository.EquipeRepository;
import tn.enetcom.gestionabsences.service.exception.RegleMetierException;
import tn.enetcom.gestionabsences.service.exception.RessourceIntrouvableException;

@Service
@Transactional
public class EquipeService {

    private final EquipeRepository equipeRepository;
    private final EmployeRepository employeRepository;

    public EquipeService(EquipeRepository equipeRepository, EmployeRepository employeRepository) {
        this.equipeRepository = equipeRepository;
        this.employeRepository = employeRepository;
    }

    @Transactional(readOnly = true)
    public List<EquipeDto> lister() {
        return equipeRepository.findAllByOrderByNomAsc().stream().map(this::versDto).toList();
    }

    @Transactional(readOnly = true)
    public EquipeDto trouver(Long id) {
        return versDto(charger(id));
    }

    public EquipeDto creer(EquipeRequest req) {
        String nom = req.nom().trim();
        verifierNomLibre(nom, null);
        Equipe equipe = new Equipe();
        equipe.setNom(nom);
        equipe.setEffectifMinimal(req.effectifMinimal());
        return versDto(equipeRepository.save(equipe));
    }

    public EquipeDto modifier(Long id, EquipeRequest req) {
        Equipe equipe = charger(id);
        String nom = req.nom().trim();
        verifierNomLibre(nom, id);
        equipe.setNom(nom);
        equipe.setEffectifMinimal(req.effectifMinimal());
        return versDto(equipe);
    }

    /** Suppression refusée tant que l'équipe contient des employés. */
    public void supprimer(Long id) {
        Equipe equipe = charger(id);
        long membres = employeRepository.countByEquipeId(id);
        if (membres > 0) {
            throw new RegleMetierException("Impossible de supprimer l'équipe « " + equipe.getNom()
                    + " » : elle contient encore " + membres + " employé(s). "
                    + "Affectez-les à une autre équipe ou supprimez-les d'abord.");
        }
        equipeRepository.delete(equipe);
        equipeRepository.flush();
    }

    Equipe charger(Long id) {
        return equipeRepository.findById(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Équipe introuvable (id " + id + ")."));
    }

    private void verifierNomLibre(String nom, Long idCourant) {
        equipeRepository.findByNomIgnoreCase(nom)
                .filter(existante -> !existante.getId().equals(idCourant))
                .ifPresent(existante -> {
                    throw new RegleMetierException("Une équipe nommée « " + existante.getNom() + " » existe déjà.");
                });
    }

    private EquipeDto versDto(Equipe e) {
        return new EquipeDto(e.getId(), e.getNom(), e.getEffectifMinimal(),
                employeRepository.countByEquipeId(e.getId()));
    }
}
