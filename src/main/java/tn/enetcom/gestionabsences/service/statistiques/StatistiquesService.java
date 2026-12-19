package tn.enetcom.gestionabsences.service.statistiques;

import java.time.LocalDate;
import java.time.Period;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import tn.enetcom.gestionabsences.dto.EquipeOptionDto;
import tn.enetcom.gestionabsences.dto.StatistiquesMois;
import tn.enetcom.gestionabsences.dto.TableauStatistiquesDto;
import tn.enetcom.gestionabsences.dto.TableauStatistiquesDto.Decisions;
import tn.enetcom.gestionabsences.dto.TableauStatistiquesDto.JoursEquipe;
import tn.enetcom.gestionabsences.dto.TableauStatistiquesDto.PointEvolution;
import tn.enetcom.gestionabsences.dto.TableauStatistiquesDto.SoldeEmploye;
import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.Employe;
import tn.enetcom.gestionabsences.entity.Equipe;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;
import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;
import tn.enetcom.gestionabsences.repository.DemandeRepository;
import tn.enetcom.gestionabsences.repository.EmployeRepository;
import tn.enetcom.gestionabsences.repository.EquipeRepository;
import tn.enetcom.gestionabsences.service.JourOuvreService;

/** Tableau de la page /stats (nom de bean explicite : le binôme A a aussi un StatistiquesService). */
@Service("tableauStatistiquesService")
public class StatistiquesService {

    private static final int MOIS_EVOLUTION = 6;

    private final JourOuvreService jourOuvreService;
    private final DemandeRepository demandeRepository;
    private final EmployeRepository employeRepository;
    private final EquipeRepository equipeRepository;

    public StatistiquesService(JourOuvreService jourOuvreService, DemandeRepository demandeRepository,
            EmployeRepository employeRepository, EquipeRepository equipeRepository) {
        this.jourOuvreService = jourOuvreService;
        this.demandeRepository = demandeRepository;
        this.employeRepository = employeRepository;
        this.equipeRepository = equipeRepository;
    }

    /**
     * Rassemble les statistiques lues en base pour la page /stats.
     *
     * @param teamId équipe étudiée (null pour toutes les équipes)
     */
    @Transactional(readOnly = true)
    public TableauStatistiquesDto tableau(Long teamId, YearMonth mois) {
        List<Equipe> toutes = equipeRepository.findAll();
        List<Equipe> equipes = teamId == null ? toutes : List.of(equipeRepository.findById(teamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Équipe introuvable : " + teamId)));

        int effectif = 0;
        List<SoldeEmploye> soldes = new ArrayList<>();
        List<JoursEquipe> joursParEquipe = new ArrayList<>();
        Map<TypeAbsence, Decisions> decisions = new EnumMap<>(TypeAbsence.class);
        for (Equipe equipe : equipes) {
            List<Employe> membres = employeRepository.findByEquipeIdAndActifTrue(equipe.getId());
            effectif += membres.size();
            for (Employe e : membres) {
                int anciennete = Math.max(0, Period.between(e.getDateEmbauche(), mois.atEndOfMonth()).getYears());
                soldes.add(new SoldeEmploye(e.getPrenom() + " " + e.getNom(), equipe.getNom(), anciennete, e.getSoldeConge()));
            }
            joursParEquipe.add(new JoursEquipe(equipe.getNom(),
                    calculerMois(approuvees(List.of(equipe), mois), membres.size(), mois).totalJoursAbsence()));
            for (Demande d : demandeRepository.findAvecEmployeByEquipeIdAndStatutIn(equipe.getId(),
                    List.of(StatutDemande.APPROUVEE, StatutDemande.REFUSEE))) {
                boolean approuvee = d.getStatut() == StatutDemande.APPROUVEE;
                decisions.merge(d.getType(), new Decisions(approuvee ? 1 : 0, approuvee ? 0 : 1),
                        (a, b) -> new Decisions(a.approuvees() + b.approuvees(), a.refusees() + b.refusees()));
            }
        }

        List<PointEvolution> evolution = new ArrayList<>();
        for (int i = MOIS_EVOLUTION - 1; i >= 0; i--) {
            YearMonth m = mois.minusMonths(i);
            evolution.add(new PointEvolution(m.toString(),
                    calculerMois(approuvees(equipes, m), effectif, m).tauxAbsenteisme()));
        }

        return new TableauStatistiquesDto(mois.toString(), effectif,
                calculerMois(approuvees(equipes, mois), effectif, mois),
                toutes.stream().map(e -> new EquipeOptionDto(e.getId(), e.getNom())).toList(),
                joursParEquipe, decisions, evolution, soldes);
    }

    private List<Demande> approuvees(List<Equipe> equipes, YearMonth mois) {
        return equipes.stream()
                .flatMap(e -> demandeRepository.findByEquipeIdAndStatutAndPeriode(
                        e.getId(), StatutDemande.APPROUVEE, mois.atDay(1), mois.atEndOfMonth()).stream())
                .toList();
    }

    /**
     * @param approuvees    demandes deja approuvees qui touchent le mois
     * @param effectifEquipe nombre de membres de l'equipe
     * @param mois          le mois etudie
     */
    public StatistiquesMois calculerMois(List<Demande> approuvees, int effectifEquipe, YearMonth mois) {
        LocalDate premier = mois.atDay(1);
        LocalDate dernier = mois.atEndOfMonth();

        Map<TypeAbsence, Integer> parType = new EnumMap<>(TypeAbsence.class);
        int total = 0;

        for (Demande d : approuvees) {
            // On ne compte que les jours qui tombent dans le mois
            LocalDate debut = d.getDateDebut().isAfter(premier) ? d.getDateDebut() : premier;
            LocalDate fin = d.getDateFin().isBefore(dernier) ? d.getDateFin() : dernier;
            if (debut.isAfter(fin)) {
                continue;
            }
            int jours = jourOuvreService.calculerJoursOuvres(debut, fin);
            parType.merge(d.getType(), jours, Integer::sum);
            total += jours;
        }

        int joursOuvresDuMois = jourOuvreService.calculerJoursOuvres(premier, dernier);
        int capacite = effectifEquipe * joursOuvresDuMois;
        double taux = capacite == 0 ? 0 : 100.0 * total / capacite;

        return new StatistiquesMois(parType, total, joursOuvresDuMois, taux);
    }
}