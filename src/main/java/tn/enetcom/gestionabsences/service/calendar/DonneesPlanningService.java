package tn.enetcom.gestionabsences.service.calendar;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tn.enetcom.gestionabsences.dto.DonneesPlanningDto;
import tn.enetcom.gestionabsences.dto.DonneesPlanningDto.AbsencePlanning;
import tn.enetcom.gestionabsences.dto.DonneesPlanningDto.EmployePlanning;
import tn.enetcom.gestionabsences.dto.DonneesPlanningDto.EquipePlanning;
import tn.enetcom.gestionabsences.dto.DonneesPlanningDto.FeriePlanning;
import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.Employe;
import tn.enetcom.gestionabsences.entity.enums.RoleEmploye;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;
import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;
import tn.enetcom.gestionabsences.repository.DemandeRepository;
import tn.enetcom.gestionabsences.repository.EmployeRepository;
import tn.enetcom.gestionabsences.repository.EquipeRepository;
import tn.enetcom.gestionabsences.repository.JourFerieRepository;

/** Alimente les calendriers, « Mes demandes », la saisie et l'optimisation depuis la base. */
@Service
@Transactional(readOnly = true)
public class DonneesPlanningService {

    private final EmployeRepository employeRepository;
    private final EquipeRepository equipeRepository;
    private final JourFerieRepository jourFerieRepository;
    private final DemandeRepository demandeRepository;

    public DonneesPlanningService(EmployeRepository employeRepository, EquipeRepository equipeRepository,
            JourFerieRepository jourFerieRepository, DemandeRepository demandeRepository) {
        this.employeRepository = employeRepository;
        this.equipeRepository = equipeRepository;
        this.jourFerieRepository = jourFerieRepository;
        this.demandeRepository = demandeRepository;
    }

    /**
     * @param prenom prénom de l'utilisateur choisi à la connexion. Le rôle vient de la base, pas de l'URL.
     *               À remplacer par l'utilisateur authentifié après l'intégration de la connexion (Binôme A).
     */
    public DonneesPlanningDto pour(String prenom) {
        Map<Long, Employe> actifs = employeRepository.findAll().stream()
                .filter(employe -> Boolean.TRUE.equals(employe.getActif()))
                .collect(Collectors.toMap(Employe::getId, Function.identity()));
        Employe utilisateur = trouver(prenom, actifs);

        return new DonneesPlanningDto(
                utilisateur.getId(),
                equipeRepository.findAll().stream()
                        .map(equipe -> new EquipePlanning(equipe.getId(), equipe.getNom(), equipe.getEffectifMinimal()))
                        .toList(),
                actifs.values().stream().map(employe -> versEmploye(employe, utilisateur)).toList(),
                jourFerieRepository.findAll().stream()
                        .map(ferie -> new FeriePlanning(ferie.getDate(), ferie.getLibelle()))
                        .toList(),
                demandeRepository.findAll().stream()
                        .filter(demande -> actifs.containsKey(demande.getEmploye().getId()))
                        .filter(demande -> estVisible(demande, utilisateur))
                        .map(demande -> versAbsence(demande, utilisateur))
                        .toList());
    }

    private static Employe trouver(String prenom, Map<Long, Employe> actifs) {
        List<Employe> trouves = actifs.values().stream()
                .filter(employe -> employe.getPrenom().equalsIgnoreCase(prenom.trim()))
                .toList();
        if (trouves.size() != 1) {
            throw new IllegalArgumentException(trouves.isEmpty()
                    ? "Aucun employé actif nommé " + prenom + " dans la base de données."
                    : "Plusieurs employés actifs se nomment " + prenom + " dans la base de données.");
        }
        return trouves.get(0);
    }

    /** RG-04 : l'employé lui-même, le manager de son équipe et les RH. */
    private static boolean aDroitAuDetail(Employe concerne, Employe utilisateur) {
        return concerne.getId().equals(utilisateur.getId())
                || utilisateur.isRh()
                || utilisateur.isManager()
                        && concerne.getEquipe().getId().equals(utilisateur.getEquipe().getId());
    }

    /** Les demandes refusées ou annulées ne sont visibles que de leur auteur. */
    private static boolean estVisible(Demande demande, Employe utilisateur) {
        return demande.getStatut() == StatutDemande.APPROUVEE
                || demande.getStatut() == StatutDemande.EN_ATTENTE
                || demande.getEmploye().getId().equals(utilisateur.getId());
    }

    private static EmployePlanning versEmploye(Employe employe, Employe utilisateur) {
        RoleEmploye role = employe.getRole() == null ? RoleEmploye.EMPLOYE : employe.getRole();
        return new EmployePlanning(employe.getId(), employe.getPrenom(), employe.getNom(), role.name(),
                employe.getEquipe().getId(), employe.getAnciennete(),
                aDroitAuDetail(employe, utilisateur) ? employe.getSoldeConge() : null);
    }

    private static AbsencePlanning versAbsence(Demande demande, Employe utilisateur) {
        Employe auteur = demande.getEmploye();
        boolean detail = aDroitAuDetail(auteur, utilisateur);
        boolean confidentiel = demande.getType() == TypeAbsence.MALADIE
                || demande.getType() == TypeAbsence.CONGE_NAISSANCE
                || demande.getType() == TypeAbsence.CONGE_DECES;
        return new AbsencePlanning(demande.getId(), auteur.getId(),
                confidentiel && !detail ? "ABSENT" : demande.getType().name(),
                demande.getStatut().name(), demande.getDateDebut(), demande.getDateFin(), demande.getDuree(),
                demande.getDateCreation(), detail ? demande.getCommentaireDecision() : null);
    }
}
