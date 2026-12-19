package tn.enetcom.gestionabsences.service.optimization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import tn.enetcom.gestionabsences.dto.DemandeOptimiseeItemDto;
import tn.enetcom.gestionabsences.dto.PlanOptimisationResponseDto;
import tn.enetcom.gestionabsences.dto.ValidationPlanRequestDto;
import tn.enetcom.gestionabsences.dto.ValidationPlanResponseDto;
import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.Employe;
import tn.enetcom.gestionabsences.entity.Equipe;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;
import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;
import tn.enetcom.gestionabsences.repository.DemandeRepository;
import tn.enetcom.gestionabsences.repository.EmployeRepository;
import tn.enetcom.gestionabsences.repository.EquipeRepository;
import tn.enetcom.gestionabsences.repository.JourFerieRepository;

/**
 * M6 - Sprint 5 : tests des scenarios 5 et 7 du sujet.
 *
 * Equipe Support : 5 membres (Nadia, Lea, Karim, Sonia, Paul), effectif minimal 4,
 * donc au plus 1 absent par jour ouvre.
 * Karim et Paul ont eu un conge paye en aout 2026 : rotation = 0 pour eux.
 */
@ExtendWith(MockitoExtension.class)
class ScenariosOptimisationTest {

    private static final long EQUIPE_ID = 1L;
    private static final int EFFECTIF_TOTAL = 5;
    private static final int EFFECTIF_MINIMAL = 4;

    private static final long LEA = 2L;
    private static final long KARIM = 3L;
    private static final long SONIA = 4L;
    private static final long PAUL = 5L;

    @Mock
    private DemandeRepository demandeRepository;

    @Mock
    private EquipeRepository equipeRepository;

    @Mock
    private EmployeRepository employeRepository;

    @Mock
    private JourFerieRepository jourFerieRepository;

    private OptimisationPlanService planService;
    private Equipe support;

    @BeforeEach
    void setUp() {
        planService = new OptimisationPlanService(
                demandeRepository,
                equipeRepository,
                employeRepository,
                jourFerieRepository,
                new OptimisationService(new ScoreService()));

        support = new Equipe();
        support.setId(EQUIPE_ID);
        support.setNom("Support");
        support.setEffectifMinimal(EFFECTIF_MINIMAL);
    }

    // ------------------------------------------------------------------
    // Scenario 5 : optimisation automatique des demandes concurrentes
    // ------------------------------------------------------------------

    @Test
    void scenario5_seuleSoniaAccordee_scoresEtValeurs() {
        PlanOptimisationResponseDto plan = lancerScenario5();

        Map<Long, DemandeOptimiseeItemDto> optimise = parEmploye(plan.items());
        assertEquals(4, optimise.size());

        // Sonia : 5 x 1 + 3 = 8, valeur 8 x 5 = 40
        assertTrue(optimise.get(SONIA).granted());
        assertEquals(8, optimise.get(SONIA).score());
        assertEquals(5, optimise.get(SONIA).joursOuvres());
        assertEquals(40, optimise.get(SONIA).valeur());

        // Lea 7, Karim 6, Paul 1 : refusees
        assertFalse(optimise.get(LEA).granted());
        assertEquals(7, optimise.get(LEA).score());
        assertFalse(optimise.get(KARIM).granted());
        assertEquals(6, optimise.get(KARIM).score());
        assertFalse(optimise.get(PAUL).granted());
        assertEquals(1, optimise.get(PAUL).score());

        assertEquals(1, plan.items().stream().filter(DemandeOptimiseeItemDto::granted).count());
        assertEquals(40, plan.valeurOptimisee());
    }

    @Test
    void scenario5_comparaisonOrdreArrivee_seulPaulAccorde_40contre5() {
        PlanOptimisationResponseDto plan = lancerScenario5();

        Map<Long, DemandeOptimiseeItemDto> fifo = parEmploye(plan.fifo());
        assertTrue(fifo.get(PAUL).granted());
        assertEquals(5, fifo.get(PAUL).valeur());
        assertFalse(fifo.get(KARIM).granted());
        assertFalse(fifo.get(LEA).granted());
        assertFalse(fifo.get(SONIA).granted());

        assertEquals(40, plan.valeurOptimisee());
        assertEquals(5, plan.valeurFifo());
        assertEquals(35, plan.gain());
    }

    @Test
    void scenario5_effectifMinimalJamaisViole() {
        PlanOptimisationResponseDto plan = lancerScenario5();

        verifierCouverture(plan.items(), List.of(), plan.dateDebut(), plan.dateFin());
        verifierCouverture(plan.fifo(), List.of(), plan.dateDebut(), plan.dateFin());
    }

    @Test
    void scenario5_validerLaProposition_appliqueLesDecisions() {
        PlanOptimisationResponseDto plan = lancerScenario5();

        Demande sonia = demande(104L, SONIA, "Sonia", 3, new BigDecimal("12"), StatutDemande.EN_ATTENTE,
                LocalDate.of(2027, 8, 16), LocalDate.of(2027, 8, 20), LocalDateTime.of(2027, 7, 1, 12, 0));
        Demande lea = demande(103L, LEA, "Lea", 2, new BigDecimal("6"), StatutDemande.EN_ATTENTE,
                LocalDate.of(2027, 8, 16), LocalDate.of(2027, 8, 20), LocalDateTime.of(2027, 7, 1, 11, 0));
        Demande karim = demande(102L, KARIM, "Karim", 6, new BigDecimal("15"), StatutDemande.EN_ATTENTE,
                LocalDate.of(2027, 8, 16), LocalDate.of(2027, 8, 20), LocalDateTime.of(2027, 7, 1, 10, 0));
        Demande paul = demande(101L, PAUL, "Paul", 1, new BigDecimal("5"), StatutDemande.EN_ATTENTE,
                LocalDate.of(2027, 8, 16), LocalDate.of(2027, 8, 20), LocalDateTime.of(2027, 7, 1, 9, 0));
        for (Demande d : List.of(sonia, lea, karim, paul)) {
            when(demandeRepository.findById(d.getId())).thenReturn(Optional.of(d));
        }

        // Meme construction de la requete que le bouton « Valider la proposition » (planning.js)
        List<Long> accordees = plan.items().stream().filter(DemandeOptimiseeItemDto::granted)
                .map(DemandeOptimiseeItemDto::demandeId).toList();
        List<Long> refusees = plan.items().stream().filter(i -> !i.granted())
                .map(DemandeOptimiseeItemDto::demandeId).toList();

        ValidationPlanResponseDto res = planService.validerPlan(
                new ValidationPlanRequestDto(accordees, refusees, "Planification optimisée validée"));

        assertEquals(1, res.nbApprouvees());
        assertEquals(3, res.nbRefusees());
        assertEquals(StatutDemande.APPROUVEE, sonia.getStatut());
        assertEquals(StatutDemande.REFUSEE, lea.getStatut());
        assertEquals(StatutDemande.REFUSEE, karim.getStatut());
        assertEquals(StatutDemande.REFUSEE, paul.getStatut());

        // Seul le solde de Sonia bouge (12 - 5 = 7)
        assertEquals(0, new BigDecimal("7").compareTo(sonia.getEmploye().getSoldeConge()));
        assertEquals(0, new BigDecimal("6").compareTo(lea.getEmploye().getSoldeConge()));
        assertEquals(0, new BigDecimal("15").compareTo(karim.getEmploye().getSoldeConge()));
        assertEquals(0, new BigDecimal("5").compareTo(paul.getEmploye().getSoldeConge()));
    }

    // ------------------------------------------------------------------
    // Scenario 7 : mise a jour et re-optimisation
    // ------------------------------------------------------------------

    @Test
    void scenario7_reoptimisationSemaine23au27aout_karimAccorde() {
        PlanOptimisationResponseDto plan = lancerScenario7();

        assertEquals(LocalDate.of(2027, 8, 23), plan.dateDebut());
        assertEquals(LocalDate.of(2027, 8, 27), plan.dateFin());
        assertEquals(1, plan.items().size());

        DemandeOptimiseeItemDto karim = plan.items().get(0);
        assertEquals(KARIM, karim.employeId());
        assertTrue(karim.granted(), "Aucun conflit : la demande de Karim doit etre accordee");
        // Karim : pas de rotation (conge en aout 2026), 6 ans d'anciennete => score 6, valeur 6 x 5
        assertEquals(6, karim.score());
        assertEquals(5, karim.joursOuvres());
        assertEquals(30, karim.valeur());
        assertEquals(30, plan.valeurOptimisee());

        verifierCouverture(plan.items(), List.of(), plan.dateDebut(), plan.dateFin());
    }

    @Test
    void scenario7_reoptimisationNeLitQueLaSemaineDemandee() {
        lancerScenario7();

        LocalDate debut = LocalDate.of(2027, 8, 23);
        LocalDate fin = LocalDate.of(2027, 8, 27);
        verify(demandeRepository).findByEquipeIdAndStatutAndTypeAndPeriode(
                eq(EQUIPE_ID), eq(StatutDemande.EN_ATTENTE), eq(TypeAbsence.CONGE_PAYE), eq(debut), eq(fin));
        verify(demandeRepository).findByEquipeIdAndStatutAndPeriode(
                eq(EQUIPE_ID), eq(StatutDemande.APPROUVEE), eq(debut), eq(fin));
        // Calcul en lecture seule : rien n'est enregistre avant la validation
        verify(demandeRepository, never()).save(any());
        verify(employeRepository, never()).save(any());
    }

    @Test
    void scenario7_validation_neToucheQueKarim_lesAutresSemainesRestentIntactes() {
        Demande karim = demande(201L, KARIM, "Karim", 6, new BigDecimal("15"), StatutDemande.EN_ATTENTE,
                LocalDate.of(2027, 8, 23), LocalDate.of(2027, 8, 27), LocalDateTime.of(2027, 8, 2, 9, 0));
        // Semaine precedente deja validee au scenario 5 : ne doit pas changer
        Demande soniaSemaine16 = demande(104L, SONIA, "Sonia", 3, new BigDecimal("7"), StatutDemande.APPROUVEE,
                LocalDate.of(2027, 8, 16), LocalDate.of(2027, 8, 20), LocalDateTime.of(2027, 7, 1, 12, 0));
        when(demandeRepository.findById(201L)).thenReturn(Optional.of(karim));

        ValidationPlanResponseDto res = planService.validerPlan(
                new ValidationPlanRequestDto(List.of(201L), List.of(), "Ré-optimisation 23-27 août"));

        assertEquals(1, res.nbApprouvees());
        assertEquals(0, res.nbRefusees());
        assertEquals(StatutDemande.APPROUVEE, karim.getStatut());
        assertEquals(0, new BigDecimal("10").compareTo(karim.getEmploye().getSoldeConge()));

        assertEquals(StatutDemande.APPROUVEE, soniaSemaine16.getStatut());
        assertEquals(0, new BigDecimal("7").compareTo(soniaSemaine16.getEmploye().getSoldeConge()));
        verify(demandeRepository, never()).findById(104L);
        verify(demandeRepository, never()).save(soniaSemaine16);
    }

    // ------------------------------------------------------------------
    // Donnees et outils
    // ------------------------------------------------------------------

    private PlanOptimisationResponseDto lancerScenario5() {
        LocalDate debut = LocalDate.of(2027, 8, 16);
        LocalDate fin = LocalDate.of(2027, 8, 20);
        preparerEquipe();

        // Ordre de depot : Paul, Karim, Lea, Sonia
        List<Demande> candidates = List.of(
                demande(101L, PAUL, "Paul", 1, new BigDecimal("5"), StatutDemande.EN_ATTENTE, debut, fin,
                        LocalDateTime.of(2027, 7, 1, 9, 0)),
                demande(102L, KARIM, "Karim", 6, new BigDecimal("15"), StatutDemande.EN_ATTENTE, debut, fin,
                        LocalDateTime.of(2027, 7, 1, 10, 0)),
                demande(103L, LEA, "Lea", 2, new BigDecimal("6"), StatutDemande.EN_ATTENTE, debut, fin,
                        LocalDateTime.of(2027, 7, 1, 11, 0)),
                demande(104L, SONIA, "Sonia", 3, new BigDecimal("12"), StatutDemande.EN_ATTENTE, debut, fin,
                        LocalDateTime.of(2027, 7, 1, 12, 0)));
        when(demandeRepository.findByEquipeIdAndStatutAndPeriode(any(), any(), any(), any()))
                .thenReturn(List.of());
        when(demandeRepository.findByEquipeIdAndStatutAndTypeAndPeriode(any(), any(), any(), any(), any()))
                .thenReturn(candidates);

        return planService.planifier(EQUIPE_ID, debut, fin);
    }

    private PlanOptimisationResponseDto lancerScenario7() {
        LocalDate debut = LocalDate.of(2027, 8, 23);
        LocalDate fin = LocalDate.of(2027, 8, 27);
        preparerEquipe();

        // Personne n'est absent du 23 au 27 aout ; seule la nouvelle demande de Karim est en attente
        when(demandeRepository.findByEquipeIdAndStatutAndPeriode(any(), any(), any(), any()))
                .thenReturn(List.of());
        when(demandeRepository.findByEquipeIdAndStatutAndTypeAndPeriode(any(), any(), any(), any(), any()))
                .thenReturn(List.of(demande(201L, KARIM, "Karim", 6, new BigDecimal("15"), StatutDemande.EN_ATTENTE,
                        debut, fin, LocalDateTime.of(2027, 8, 2, 9, 0))));

        return planService.planifier(EQUIPE_ID, debut, fin);
    }

    private void preparerEquipe() {
        when(equipeRepository.findById(EQUIPE_ID)).thenReturn(Optional.of(support));
        when(employeRepository.countByEquipeIdAndActifTrue(EQUIPE_ID)).thenReturn((long) EFFECTIF_TOTAL);
        when(jourFerieRepository.findByDateBetween(any(), any())).thenReturn(List.of());
        // Karim et Paul ont eu un conge paye en aout 2026
        when(demandeRepository.findEmployeIdsAvecCongeApprouveSurPeriode(any(), any(), any(), any(), any()))
                .thenReturn(Set.of(KARIM, PAUL));
    }

    private Demande demande(Long id, Long empId, String prenom, int anciennete, BigDecimal solde,
            StatutDemande statut, LocalDate debut, LocalDate fin, LocalDateTime creation) {
        Employe emp = new Employe();
        emp.setId(empId);
        emp.setPrenom(prenom);
        emp.setNom("Support");
        emp.setAnciennete(anciennete);
        emp.setSoldeConge(solde);
        emp.setEquipe(support);

        Demande d = new Demande();
        d.setId(id);
        d.setReference("DEM-" + id);
        d.setEmploye(emp);
        d.setType(TypeAbsence.CONGE_PAYE);
        d.setStatut(statut);
        d.setDateDebut(debut);
        d.setDateFin(fin);
        d.setDuree(new BigDecimal("5"));
        d.setDateCreation(creation);
        return d;
    }

    private static Map<Long, DemandeOptimiseeItemDto> parEmploye(List<DemandeOptimiseeItemDto> items) {
        return items.stream().collect(Collectors.toMap(DemandeOptimiseeItemDto::employeId, Function.identity()));
    }

    /** Pour chaque jour ouvre de la periode, le nombre de presents reste >= effectif minimal. */
    private static void verifierCouverture(List<DemandeOptimiseeItemDto> items, List<Demande> dejaApprouvees,
            LocalDate debut, LocalDate fin) {
        List<LocalDate[]> absences = new ArrayList<>();
        items.stream().filter(DemandeOptimiseeItemDto::granted)
                .forEach(i -> absences.add(new LocalDate[] { i.dateDebut(), i.dateFin() }));
        dejaApprouvees.forEach(d -> absences.add(new LocalDate[] { d.getDateDebut(), d.getDateFin() }));

        for (LocalDate jour = debut; !jour.isAfter(fin); jour = jour.plusDays(1)) {
            if (jour.getDayOfWeek() == DayOfWeek.SATURDAY || jour.getDayOfWeek() == DayOfWeek.SUNDAY) {
                continue;
            }
            final LocalDate j = jour;
            long absents = absences.stream().filter(a -> !j.isBefore(a[0]) && !j.isAfter(a[1])).count();
            long presents = EFFECTIF_TOTAL - absents;
            assertTrue(presents >= EFFECTIF_MINIMAL,
                    "Effectif minimal viole le " + jour + " : " + presents + " presents sur " + EFFECTIF_MINIMAL + " requis");
        }
    }
}
