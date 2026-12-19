package tn.enetcom.gestionabsences.service.optimization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import tn.enetcom.gestionabsences.dto.PlanOptimisationResponseDto;
import tn.enetcom.gestionabsences.dto.ValidationPlanRequestDto;
import tn.enetcom.gestionabsences.dto.ValidationPlanResponseDto;
import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.Employe;
import tn.enetcom.gestionabsences.entity.Equipe;
import tn.enetcom.gestionabsences.entity.JournalAction;
import tn.enetcom.gestionabsences.entity.enums.RoleEmploye;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;
import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;
import tn.enetcom.gestionabsences.repository.DemandeRepository;
import tn.enetcom.gestionabsences.repository.EmployeRepository;
import tn.enetcom.gestionabsences.repository.EquipeRepository;
import tn.enetcom.gestionabsences.repository.JourFerieRepository;
import tn.enetcom.gestionabsences.repository.JournalActionRepository;
import tn.enetcom.gestionabsences.service.notification.EmailNotificationService;

@ExtendWith(MockitoExtension.class)
class OptimisationPlanServiceTest {

    @Mock
    private DemandeRepository demandeRepository;

    @Mock
    private EquipeRepository equipeRepository;

    @Mock
    private EmployeRepository employeRepository;

    @Mock
    private JourFerieRepository jourFerieRepository;

    @Mock
    private JournalActionRepository journalActionRepository;

    @Mock
    private EmailNotificationService emailNotificationService;

    private OptimisationPlanService planService;

    @BeforeEach
    void setUp() {
        OptimisationService optimisationService = new OptimisationService(new ScoreService());
        planService = new OptimisationPlanService(
                demandeRepository,
                equipeRepository,
                employeRepository,
                jourFerieRepository,
                optimisationService,
                journalActionRepository,
                emailNotificationService
        );
    }

    private Demande creerDemande(Long id, Long empId, String prenom, String nom, int anciennete, LocalDateTime dateCreation) {
        Equipe equipe = new Equipe();
        equipe.setId(1L);
        equipe.setNom("Support");
        equipe.setEffectifMinimal(4);

        Employe emp = new Employe();
        emp.setId(empId);
        emp.setPrenom(prenom);
        emp.setNom(nom);
        emp.setDateEmbauche(LocalDate.of(2027, 1, 15).minusYears(anciennete));
        emp.setSoldeConge(new BigDecimal("20.00"));
        emp.setEquipe(equipe);

        Demande d = new Demande();
        d.setId(id);
        d.setReference("DEM-" + id);
        d.setEmploye(emp);
        d.setType(TypeAbsence.CONGE_PAYE);
        d.setStatut(StatutDemande.EN_ATTENTE);
        d.setDateDebut(LocalDate.of(2027, 8, 16));
        d.setDateFin(LocalDate.of(2027, 8, 20));
        d.setDuree(new BigDecimal("5"));
        d.setDateCreation(dateCreation);

        return d;
    }

    @Test
    void planifier_scenario5_calculeGloutonEtFifoAvecGain() {
        Equipe equipe = new Equipe();
        equipe.setId(1L);
        equipe.setNom("Support");
        equipe.setEffectifMinimal(4);

        when(equipeRepository.findById(1L)).thenReturn(Optional.of(equipe));
        when(employeRepository.countByEquipeIdAndActifTrue(1L)).thenReturn(5L);
        when(jourFerieRepository.findByDateBetween(any(), any())).thenReturn(List.of());

        // Karim (id 3) et Paul (id 5) avaient un conge en aout 2026
        when(demandeRepository.findEmployeIdsAvecCongeApprouveSurPeriode(any(), any(), any(), any(), any()))
                .thenReturn(Set.of(3L, 5L));

        when(demandeRepository.findByEquipeIdAndStatutAndPeriode(any(), any(), any(), any()))
                .thenReturn(List.of());

        // Ordre d'arrivée Scénario 5 : Paul, Karim, Léa, Sonia
        Demande paul = creerDemande(101L, 5L, "Paul", "Dubois", 1, LocalDateTime.of(2027, 7, 1, 9, 0));
        Demande karim = creerDemande(102L, 3L, "Karim", "Trabelsi", 6, LocalDateTime.of(2027, 7, 1, 10, 0));
        Demande lea = creerDemande(103L, 2L, "Léa", "Martin", 2, LocalDateTime.of(2027, 7, 1, 11, 0));
        Demande sonia = creerDemande(104L, 4L, "Sonia", "Dridi", 3, LocalDateTime.of(2027, 7, 1, 12, 0));

        when(demandeRepository.findByEquipeIdAndStatutAndTypeAndPeriode(any(), any(), any(), any(), any()))
                .thenReturn(List.of(paul, karim, lea, sonia));

        PlanOptimisationResponseDto response = planService.planifier(
                1L,
                LocalDate.of(2027, 8, 16),
                LocalDate.of(2027, 8, 20)
        );

        assertNotNull(response);
        assertEquals(40, response.valeurOptimisee());
        assertEquals(5, response.valeurFifo());
        assertEquals(35, response.gain());

        // Vérification de la proposition optimisée (Glouton) : Sonia accordée
        assertEquals(4, response.items().size());
        assertTrue(response.items().stream().anyMatch(i -> i.employeId().equals(4L) && i.granted() && i.valeur() == 40));
        assertTrue(response.items().stream().anyMatch(i -> i.employeId().equals(5L) && !i.granted()));

        // Vérification de la comparaison FIFO : Paul accordé
        assertEquals(4, response.fifo().size());
        assertTrue(response.fifo().stream().anyMatch(i -> i.employeId().equals(5L) && i.granted() && i.valeur() == 5));
        assertTrue(response.fifo().stream().anyMatch(i -> i.employeId().equals(4L) && !i.granted()));
    }

    @Test
    void validerPlan_appliqueDecisionsEtMetAJourSoldes() {
        Demande sonia = creerDemande(104L, 4L, "Sonia", "Dridi", 3, LocalDateTime.of(2027, 7, 1, 12, 0));
        Demande paul = creerDemande(101L, 5L, "Paul", "Dubois", 1, LocalDateTime.of(2027, 7, 1, 9, 0));

        when(demandeRepository.findById(104L)).thenReturn(Optional.of(sonia));
        when(demandeRepository.findById(101L)).thenReturn(Optional.of(paul));

        ValidationPlanRequestDto req = new ValidationPlanRequestDto(
                List.of(104L),
                List.of(101L),
                "Proposition optimisée validée"
        );

        ValidationPlanResponseDto res = planService.validerPlan(req);

        assertEquals(1, res.nbApprouvees());
        assertEquals(1, res.nbRefusees());

        // Sonia approuvée et solde décompté (20 - 5 = 15)
        assertEquals(StatutDemande.APPROUVEE, sonia.getStatut());
        assertEquals(new BigDecimal("15.00"), sonia.getEmploye().getSoldeConge());
        verify(employeRepository).save(sonia.getEmploye());
        verify(demandeRepository).save(sonia);

        // Paul refusé
        assertEquals(StatutDemande.REFUSEE, paul.getStatut());
        verify(demandeRepository).save(paul);
    }

    @Test
    void validerPlan_enregistreJournalEtNotifieParEmail() {
        Demande sonia = creerDemande(104L, 4L, "Sonia", "Dridi", 3, LocalDateTime.of(2027, 7, 1, 12, 0));
        Demande paul = creerDemande(101L, 5L, "Paul", "Dubois", 1, LocalDateTime.of(2027, 7, 1, 9, 0));

        when(demandeRepository.findById(104L)).thenReturn(Optional.of(sonia));
        when(demandeRepository.findById(101L)).thenReturn(Optional.of(paul));

        planService.validerPlan(new ValidationPlanRequestDto(List.of(104L), List.of(101L), "OK Sprint 5"));

        verify(journalActionRepository, times(2)).save(any(JournalAction.class));
        verify(emailNotificationService).notifierDecision(sonia, StatutDemande.APPROUVEE, "OK Sprint 5");
        verify(emailNotificationService).notifierDecision(eq(paul), eq(StatutDemande.REFUSEE), anyString());
    }

    @Test
    void reoptimiserApresAnnulation_previentSeulementLeManagerDeLEquipe() {
        Demande lea = creerDemande(103L, 2L, "Léa", "Martin", 2, LocalDateTime.of(2027, 7, 1, 11, 0));
        lea.setStatut(StatutDemande.APPROUVEE);
        Employe nadia = creerDemande(1L, 1L, "Nadia", "Ben Salem", 8, LocalDateTime.now()).getEmploye();
        nadia.setRole(RoleEmploye.MANAGER);
        Employe karim = creerDemande(2L, 3L, "Karim", "Trabelsi", 6, LocalDateTime.now()).getEmploye();

        when(demandeRepository.findById(103L)).thenReturn(Optional.of(lea));
        when(equipeRepository.findById(1L)).thenReturn(Optional.of(lea.getEmploye().getEquipe()));
        when(employeRepository.findByEquipeIdAndActifTrue(1L)).thenReturn(List.of(nadia, lea.getEmploye(), karim));

        planService.reoptimiserApresAnnulation(103L);
        // Deuxième appel : la demande est déjà annulée, pas de second mail
        planService.reoptimiserApresAnnulation(103L);

        verify(emailNotificationService, times(1)).notifierAnnulation(lea, nadia);
        verify(emailNotificationService, never()).notifierAnnulation(lea, karim);
        verify(emailNotificationService, never()).notifierAnnulation(lea, lea.getEmploye());
    }

    @Test
    void reoptimiserApresAnnulation_retablitSoldeEtReplanifie() {
        Demande sonia = creerDemande(104L, 4L, "Sonia", "Dridi", 3, LocalDateTime.of(2027, 7, 1, 12, 0));
        sonia.setStatut(StatutDemande.APPROUVEE);
        sonia.getEmploye().setSoldeConge(new BigDecimal("15.00"));

        Demande lea = creerDemande(103L, 2L, "Léa", "Martin", 2, LocalDateTime.of(2027, 7, 1, 11, 0));

        when(demandeRepository.findById(104L)).thenReturn(Optional.of(sonia));
        when(equipeRepository.findById(1L)).thenReturn(Optional.of(sonia.getEmploye().getEquipe()));
        when(employeRepository.countByEquipeIdAndActifTrue(1L)).thenReturn(5L);
        when(demandeRepository.findByEquipeIdAndStatutAndTypeAndPeriode(any(), any(), any(), any(), any()))
                .thenReturn(List.of(lea));

        PlanOptimisationResponseDto plan = planService.reoptimiserApresAnnulation(104L);

        assertEquals(StatutDemande.ANNULEE, sonia.getStatut());
        assertEquals(new BigDecimal("20.00"), sonia.getEmploye().getSoldeConge());
        verify(employeRepository).save(sonia.getEmploye());
        verify(journalActionRepository).save(any(JournalAction.class));
        assertNotNull(plan);
        assertEquals(1, plan.items().size());
        assertTrue(plan.items().get(0).granted());
        assertEquals(2L, plan.items().get(0).employeId());
    }
}
