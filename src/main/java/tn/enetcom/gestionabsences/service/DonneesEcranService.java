package tn.enetcom.gestionabsences.service;

import java.time.YearMonth;
import java.util.List;
import java.util.Set;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tn.enetcom.gestionabsences.dto.DonneesEcranDto;
import tn.enetcom.gestionabsences.dto.DonneesEcranDto.DemandeEcran;
import tn.enetcom.gestionabsences.dto.DonneesEcranDto.EmployeEcran;
import tn.enetcom.gestionabsences.dto.DonneesEcranDto.EquipeEcran;
import tn.enetcom.gestionabsences.dto.DonneesEcranDto.JourFerieEcran;
import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.Employe;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;
import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;
import tn.enetcom.gestionabsences.repository.DemandeRepository;
import tn.enetcom.gestionabsences.repository.EmployeRepository;
import tn.enetcom.gestionabsences.repository.EquipeRepository;
import tn.enetcom.gestionabsences.repository.JourFerieRepository;
import tn.enetcom.gestionabsences.service.auth.AccesDemandes;
import tn.enetcom.gestionabsences.service.exception.AccesInterditException;

/**
 * Remplace les données fictives de la maquette par celles de la base, pour que les pages des trois binômes
 * montrent la même chose.
 * - RH : toutes les équipes ; manager : son équipe ;
 * - employé : ses demandes, et les absences de ses collègues sans motif confidentiel ni solde (RG-04).
 */
@Service
@Transactional(readOnly = true)
public class DonneesEcranService {

    private static final Set<TypeAbsence> CONFIDENTIELS =
            Set.of(TypeAbsence.MALADIE, TypeAbsence.CONGE_NAISSANCE, TypeAbsence.CONGE_DECES);

    private final DemandeRepository demandes;
    private final EmployeRepository employes;
    private final EquipeRepository equipes;
    private final JourFerieRepository joursFeries;
    private final StatistiquesService statistiques;

    public DonneesEcranService(DemandeRepository demandes, EmployeRepository employes, EquipeRepository equipes,
            JourFerieRepository joursFeries, StatistiquesService statistiques) {
        this.demandes = demandes;
        this.employes = employes;
        this.equipes = equipes;
        this.joursFeries = joursFeries;
        this.statistiques = statistiques;
    }

    public DonneesEcranDto pour(Authentication compte) {
        boolean rh = AccesDemandes.estRh(compte);
        boolean manager = AccesDemandes.aLeRole(compte, "ROLE_MANAGER");
        Employe moi = employes.findByEmailIgnoreCase(compte.getName()).orElseThrow(() -> new AccesInterditException(
                "Aucun employé n'est associé au compte " + compte.getName() + "."));
        Long equipe = moi.getEquipe().getId();

        List<Employe> visibles = rh ? employes.findAllByOrderByNomAscPrenomAsc()
                : employes.findByEquipeIdOrderByNomAscPrenomAsc(equipe);
        List<StatutDemande> statuts = List.of(StatutDemande.values());
        List<Demande> liste = rh ? demandes.findAvecEmployeByStatutIn(statuts)
                : demandes.findAvecEmployeByEquipeIdAndStatutIn(equipe, statuts);
        int conflits = rh ? statistiques.pourRh(YearMonth.now(), null).total().conflitsDetectes()
                : manager ? statistiques.pourManager(compte.getName(), YearMonth.now()).total().conflitsDetectes() : 0;

        return new DonneesEcranDto(moi.getId(),
                equipes.findAllByOrderByNomAsc().stream()
                        .filter(e -> rh || e.getId().equals(equipe))
                        .map(e -> new EquipeEcran(e.getId(), e.getNom(), e.getEffectifMinimal())).toList(),
                visibles.stream()
                        .filter(e -> Boolean.TRUE.equals(e.getActif()) || e.getId().equals(moi.getId()))
                        .map(e -> new EmployeEcran(e.getId(), e.getNomComplet(), e.getEmail(), e.getRole().name(),
                                e.getEquipe().getId(),
                                rh || manager || e.getId().equals(moi.getId()) ? e.getSoldeConge() : null,
                                e.getAnciennete())).toList(),
                joursFeries.findAllByOrderByDateAsc().stream()
                        .map(j -> new JourFerieEcran(j.getId(), j.getDate(), j.getLibelle())).toList(),
                liste.stream()
                        .filter(d -> rh || manager || estA(d, moi) || d.getStatut() == StatutDemande.APPROUVEE
                                || d.getStatut() == StatutDemande.EN_ATTENTE)
                        .map(d -> versEcran(d, rh || manager, estA(d, moi))).toList(),
                conflits);
    }

    private static boolean estA(Demande d, Employe employe) {
        return d.getEmploye().getId().equals(employe.getId());
    }

    private static DemandeEcran versEcran(Demande d, boolean valideur, boolean sienne) {
        boolean detail = valideur || sienne;
        boolean masque = !detail && CONFIDENTIELS.contains(d.getType());
        return new DemandeEcran(d.getId(), d.getEmploye().getId(), masque ? "ABSENT" : d.getType().name(),
                d.getDateDebut(), d.getDateFin(), d.getDuree(), d.getStatut().name(), d.getDateCreation(),
                detail ? d.getDateDecision() : null,
                valideur && !sienne ? d.getReferenceJustificatif() : null,
                detail ? d.getCommentaireDecision() : null);
    }
}
