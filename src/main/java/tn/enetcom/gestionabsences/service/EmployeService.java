package tn.enetcom.gestionabsences.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tn.enetcom.gestionabsences.dto.EmployeDto;
import tn.enetcom.gestionabsences.dto.EmployeRequest;
import tn.enetcom.gestionabsences.entity.Employe;
import tn.enetcom.gestionabsences.entity.Equipe;
import tn.enetcom.gestionabsences.entity.enums.RoleEmploye;
import tn.enetcom.gestionabsences.repository.EmployeRepository;
import tn.enetcom.gestionabsences.service.exception.RegleMetierException;
import tn.enetcom.gestionabsences.service.exception.RessourceIntrouvableException;

@Service
@Transactional
public class EmployeService {

    private final EmployeRepository employeRepository;
    private final EquipeService equipeService;

    public EmployeService(EmployeRepository employeRepository, EquipeService equipeService) {
        this.employeRepository = employeRepository;
        this.equipeService = equipeService;
    }

    /** Tous les employés, ou ceux d'une équipe si {@code equipeId} est renseigné. */
    @Transactional(readOnly = true)
    public List<EmployeDto> lister(Long equipeId) {
        List<Employe> liste = equipeId == null
                ? employeRepository.findAllByOrderByNomAscPrenomAsc()
                : employeRepository.findByEquipeIdOrderByNomAscPrenomAsc(equipeId);
        return liste.stream().map(this::versDto).toList();
    }

    @Transactional(readOnly = true)
    public EmployeDto trouver(Long id) {
        return versDto(charger(id));
    }

    public EmployeDto creer(EmployeRequest req) {
        String email = normaliserEmail(req.email());
        String matricule = normaliserMatricule(req.matricule());
        verifierEmailLibre(email, null);
        verifierMatriculeLibre(matricule, null);
        Employe employe = new Employe();
        appliquer(employe, req, email, matricule);
        return versDto(employeRepository.save(employe));
    }

    public EmployeDto modifier(Long id, EmployeRequest req) {
        Employe employe = charger(id);
        String email = normaliserEmail(req.email());
        String matricule = normaliserMatricule(req.matricule());
        verifierEmailLibre(email, id);
        verifierMatriculeLibre(matricule, id);
        appliquer(employe, req, email, matricule);
        return versDto(employe);
    }

    public void supprimer(Long id) {
        Employe employe = charger(id);
        employeRepository.delete(employe);
        employeRepository.flush(); // fait remonter ici une éventuelle violation de clé étrangère (demandes...)
    }

    private void appliquer(Employe employe, EmployeRequest req, String email, String matricule) {
        Equipe equipe = equipeService.charger(req.equipeId());
        employe.setMatricule(matricule);
        employe.setNom(req.nom().trim());
        employe.setPrenom(req.prenom().trim());
        employe.setEmail(email);
        employe.setDateEmbauche(req.dateEmbauche());
        employe.setSoldeConge(req.soldeConge());
        employe.setActif(estActif(req));
        employe.setRole(req.role() == null ? RoleEmploye.EMPLOYE : req.role());
        employe.setEquipe(equipe);
    }

    private static boolean estActif(EmployeRequest req) {
        return req.actif() == null || req.actif();
    }

    private Employe charger(Long id) {
        return employeRepository.findById(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Employé introuvable (id " + id + ")."));
    }

    private void verifierEmailLibre(String email, Long idCourant) {
        employeRepository.findByEmailIgnoreCase(email)
                .filter(existant -> !existant.getId().equals(idCourant))
                .ifPresent(existant -> {
                    throw new RegleMetierException("L'e-mail " + email + " est déjà utilisé par "
                            + existant.getNomComplet() + ".");
                });
    }

    private void verifierMatriculeLibre(String matricule, Long idCourant) {
        employeRepository.findByMatriculeIgnoreCase(matricule)
                .filter(existant -> !existant.getId().equals(idCourant))
                .ifPresent(existant -> {
                    throw new RegleMetierException("Le matricule " + matricule + " est déjà attribué à "
                            + existant.getNomComplet() + ".");
                });
    }

    private static String normaliserMatricule(String matricule) {
        return matricule.trim().toUpperCase();
    }

    private static String normaliserEmail(String email) {
        return email.trim().toLowerCase();
    }

    private EmployeDto versDto(Employe e) {
        Equipe equipe = e.getEquipe();
        return new EmployeDto(e.getId(), e.getMatricule(), e.getNom(), e.getPrenom(), e.getEmail(),
                e.getDateEmbauche(), e.getAnciennete(), e.getSoldeConge(), Boolean.TRUE.equals(e.getActif()),
                (e.getRole() == null ? RoleEmploye.EMPLOYE : e.getRole()).name(),
                equipe.getId(), equipe.getNom());
    }
}
