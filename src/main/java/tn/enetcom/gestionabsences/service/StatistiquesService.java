package tn.enetcom.gestionabsences.service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tn.enetcom.gestionabsences.dto.StatistiquesDto;
import tn.enetcom.gestionabsences.dto.StatistiquesDto.Decisions;
import tn.enetcom.gestionabsences.dto.StatistiquesDto.EquipeStatistiques;
import tn.enetcom.gestionabsences.dto.StatistiquesDto.PointEvolution;
import tn.enetcom.gestionabsences.dto.StatistiquesDto.Resume;
import tn.enetcom.gestionabsences.dto.StatistiquesDto.SoldeEmploye;
import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.Employe;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;
import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;
import tn.enetcom.gestionabsences.repository.DemandeRepository;
import tn.enetcom.gestionabsences.repository.EmployeRepository;
import tn.enetcom.gestionabsences.service.exception.AccesInterditException;
import tn.enetcom.gestionabsences.service.journal.JournalService;

/**
 * Statistiques (M1) : jours d'absence par équipe et par type, taux d'absentéisme, taux d'acceptation,
 * soldes restants, nombre de conflits.
 *
 * Définitions :
 * - jours d'absence = jours ouvrés (hors week-ends et jours fériés) des demandes APPROUVEE qui touchent le mois
 * - taux d'absentéisme = jours d'absence / (jours ouvrés du mois x effectif actif) x 100
 * - taux d'acceptation = approuvées / (approuvées + refusées) du mois x 100 ; les demandes annulées ne comptent pas
 * - conflits détectés = demandes refusées de l'équipe, à la saisie ou par le valideur, cumul depuis le début (comme « Cumul depuis le début » de l'écran)
 */
@Service
@Transactional(readOnly = true)
public class StatistiquesService {

    private static final int MOIS_EVOLUTION = 6;

    private final DemandeRepository demandeRepository;
    private final EmployeRepository employeRepository;
    private final JourOuvreService jourOuvreService;
    private final JournalService journal;

    public StatistiquesService(DemandeRepository demandeRepository, EmployeRepository employeRepository,
            JourOuvreService jourOuvreService, JournalService journal) {
        this.demandeRepository = demandeRepository;
        this.employeRepository = employeRepository;
        this.jourOuvreService = jourOuvreService;
        this.journal = journal;
    }

    /** RH : toutes les équipes, ou une seule si equipeId est renseigné. */
    public StatistiquesDto pourRh(YearMonth mois, Long equipeId) {
        return calculer(mois, equipeId);
    }

    /** Manager : uniquement son équipe (retrouvée par l'e-mail de son compte). */
    public StatistiquesDto pourManager(String emailManager, YearMonth mois) {
        Employe manager = employeRepository.findByEmailIgnoreCase(emailManager)
                .orElseThrow(() -> new AccesInterditException("Aucun employé n'est associé au compte " + emailManager
                        + " : impossible de déterminer votre équipe."));
        return calculer(mois, manager.getEquipe().getId());
    }

    /* ------------------------------------------------------------ Calcul */

    private StatistiquesDto calculer(YearMonth mois, Long equipeIdFiltre) {
        List<Employe> concernes = employeRepository.findAllByOrderByNomAscPrenomAsc().stream()
                .filter(e -> equipeIdFiltre == null || equipeIdFiltre.equals(e.getEquipe().getId()))
                .toList();

        Map<Long, List<Employe>> parEquipe = new LinkedHashMap<>();
        for (Employe e : concernes) {
            parEquipe.computeIfAbsent(e.getEquipe().getId(), k -> new ArrayList<>()).add(e);
        }

        LocalDate debut = mois.atDay(1);
        LocalDate fin = mois.atEndOfMonth();
        int joursOuvresMois = jourOuvreService.calculerJoursOuvres(debut, fin);

        Brut cumul = Brut.vide();
        List<EquipeStatistiques> equipes = new ArrayList<>();
        for (List<Employe> membres : parEquipe.values()) {
            Brut brut = brut(membres, debut, fin);
            cumul = cumul.plus(brut);
            equipes.add(new EquipeStatistiques(membres.get(0).getEquipe().getId(),
                    membres.get(0).getEquipe().getNom(), resume(brut, joursOuvresMois)));
        }
        equipes.sort(Comparator.comparing(EquipeStatistiques::equipeNom));

        List<PointEvolution> evolution = new ArrayList<>();
        for (int i = MOIS_EVOLUTION - 1; i >= 0; i--) {
            YearMonth m = mois.minusMonths(i);
            LocalDate d = m.atDay(1);
            LocalDate f = m.atEndOfMonth();
            int jours = jourOuvreService.calculerJoursOuvres(d, f);
            Brut somme = Brut.vide();
            for (List<Employe> membres : parEquipe.values()) {
                somme = somme.plus(brut(membres, d, f));
            }
            evolution.add(new PointEvolution(m.toString(), taux(somme.joursAbsence(), jours * somme.effectif())));
        }

        List<SoldeEmploye> soldes = concernes.stream()
                .map(e -> new SoldeEmploye(e.getId(), e.getNomComplet(), e.getEquipe().getId(),
                        e.getEquipe().getNom(), e.getAnciennete(), e.getSoldeConge()))
                .toList();

        return new StatistiquesDto(mois.toString(), joursOuvresMois, resume(cumul, joursOuvresMois), equipes,
                evolution, soldes);
    }

    /** Chiffres bruts d'une équipe sur une période. */
    private Brut brut(List<Employe> membres, LocalDate debut, LocalDate fin) {
        Long idEquipe = membres.get(0).getEquipe().getId();
        int effectif = (int) membres.stream().filter(e -> Boolean.TRUE.equals(e.getActif())).count();

        List<Demande> approuvees = demandeRepository.findDemandesEquipeSurPeriode(idEquipe, StatutDemande.APPROUVEE,
                debut, fin);
        List<Demande> refusees = demandeRepository.findDemandesEquipeSurPeriode(idEquipe, StatutDemande.REFUSEE,
                debut, fin);
        int conflits = demandeRepository.findByEmployeEquipeIdAndStatut(idEquipe, StatutDemande.REFUSEE).size()
                + journal.refusALaSaisie(membres.stream().map(Employe::getEmail).toList());

        Map<TypeAbsence, Integer> parType = zeroParType();
        for (Demande d : approuvees) {
            LocalDate a = d.getDateDebut().isAfter(debut) ? d.getDateDebut() : debut;
            LocalDate b = d.getDateFin().isBefore(fin) ? d.getDateFin() : fin;
            if (!b.isBefore(a)) {
                parType.merge(d.getType(), jourOuvreService.calculerJoursOuvres(a, b), Integer::sum);
            }
        }
        return new Brut(effectif, parType, compterParType(approuvees), compterParType(refusees), conflits);
    }

    private static Map<TypeAbsence, Integer> compterParType(List<Demande> demandes) {
        Map<TypeAbsence, Integer> nombre = zeroParType();
        demandes.forEach(d -> nombre.merge(d.getType(), 1, Integer::sum));
        return nombre;
    }

    private static Map<TypeAbsence, Integer> zeroParType() {
        Map<TypeAbsence, Integer> zero = new EnumMap<>(TypeAbsence.class);
        for (TypeAbsence t : TypeAbsence.values()) {
            zero.put(t, 0);
        }
        return zero;
    }

    private static int total(Map<TypeAbsence, Integer> parType) {
        return parType.values().stream().mapToInt(Integer::intValue).sum();
    }

    private static Map<TypeAbsence, Integer> somme(Map<TypeAbsence, Integer> a, Map<TypeAbsence, Integer> b) {
        Map<TypeAbsence, Integer> somme = new EnumMap<>(a);
        b.forEach((type, nombre) -> somme.merge(type, nombre, Integer::sum));
        return somme;
    }

    private static Resume resume(Brut b, int joursOuvresMois) {
        Map<String, Integer> joursParType = new LinkedHashMap<>();
        b.parType().forEach((type, jours) -> joursParType.put(type.name(), jours));
        Map<String, Decisions> decisions = new LinkedHashMap<>();
        b.approuvees().forEach((type, nombre) ->
                decisions.put(type.name(), new Decisions(nombre, b.refusees().get(type))));
        int approuvees = total(b.approuvees());
        int refusees = total(b.refusees());
        int decidees = approuvees + refusees;
        Double acceptation = decidees > 0 ? arrondi(100.0 * approuvees / decidees) : null;
        return new Resume(b.effectif(), b.joursAbsence(), joursParType,
                taux(b.joursAbsence(), joursOuvresMois * b.effectif()), approuvees, refusees, acceptation,
                b.conflits(), decisions);
    }

    private static double taux(int joursAbsence, int capacite) {
        return capacite > 0 ? arrondi(100.0 * joursAbsence / capacite) : 0.0;
    }

    private static double arrondi(double valeur) {
        return Math.round(valeur * 10.0) / 10.0;
    }

    /** Chiffres bruts qui s'additionnent d'une équipe à l'autre. */
    private record Brut(int effectif, Map<TypeAbsence, Integer> parType, Map<TypeAbsence, Integer> approuvees,
            Map<TypeAbsence, Integer> refusees, int conflits) {

        static Brut vide() {
            return new Brut(0, zeroParType(), zeroParType(), zeroParType(), 0);
        }

        int joursAbsence() {
            return total(parType);
        }

        Brut plus(Brut autre) {
            return new Brut(effectif + autre.effectif, somme(parType, autre.parType),
                    somme(approuvees, autre.approuvees), somme(refusees, autre.refusees), conflits + autre.conflits);
        }
    }
}