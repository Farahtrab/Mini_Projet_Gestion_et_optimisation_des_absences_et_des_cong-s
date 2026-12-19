package tn.enetcom.gestionabsences.service.optimization;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tn.enetcom.gestionabsences.dto.DemandeOptimiseeItemDto;
import tn.enetcom.gestionabsences.dto.DemandeScoree;
import tn.enetcom.gestionabsences.dto.PlanOptimisationResponseDto;
import tn.enetcom.gestionabsences.dto.ResultatOptimisation;
import tn.enetcom.gestionabsences.dto.ValidationPlanRequestDto;
import tn.enetcom.gestionabsences.dto.ValidationPlanResponseDto;
import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.Employe;
import tn.enetcom.gestionabsences.entity.Equipe;
import tn.enetcom.gestionabsences.entity.JourFerie;
import tn.enetcom.gestionabsences.entity.JournalAction;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;
import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;
import tn.enetcom.gestionabsences.repository.DemandeRepository;
import tn.enetcom.gestionabsences.repository.EmployeRepository;
import tn.enetcom.gestionabsences.repository.EquipeRepository;
import tn.enetcom.gestionabsences.repository.JourFerieRepository;
import tn.enetcom.gestionabsences.repository.JournalActionRepository;
import tn.enetcom.gestionabsences.service.notification.EmailNotificationService;

@Service
@Transactional
public class OptimisationPlanService {

    private final DemandeRepository demandeRepository;
    private final EquipeRepository equipeRepository;
    private final EmployeRepository employeRepository;
    private final JourFerieRepository jourFerieRepository;
    private final OptimisationService optimisationService;
    private final JournalActionRepository journalActionRepository;
    private final EmailNotificationService emailNotificationService;

    public OptimisationPlanService(
            DemandeRepository demandeRepository,
            EquipeRepository equipeRepository,
            EmployeRepository employeRepository,
            JourFerieRepository jourFerieRepository,
            OptimisationService optimisationService) {
        this(demandeRepository, equipeRepository, employeRepository, jourFerieRepository,
                optimisationService, null, null);
    }

    @Autowired
    public OptimisationPlanService(
            DemandeRepository demandeRepository,
            EquipeRepository equipeRepository,
            EmployeRepository employeRepository,
            JourFerieRepository jourFerieRepository,
            OptimisationService optimisationService,
            JournalActionRepository journalActionRepository,
            EmailNotificationService emailNotificationService) {
        this.demandeRepository = demandeRepository;
        this.equipeRepository = equipeRepository;
        this.employeRepository = employeRepository;
        this.jourFerieRepository = jourFerieRepository;
        this.optimisationService = optimisationService;
        this.journalActionRepository = journalActionRepository;
        this.emailNotificationService = emailNotificationService;
    }

    @Transactional(readOnly = true)
    public PlanOptimisationResponseDto planifier(Long teamId, LocalDate debut, LocalDate fin) {
        Equipe equipe = equipeRepository.findById(teamId)
                .orElseThrow(() -> new IllegalArgumentException("Équipe introuvable avec l'ID : " + teamId));

        int minStaff = equipe.getEffectifMinimal();
        long totalCount = employeRepository.countByEquipeIdAndActifTrue(teamId);
        int totalStaff = totalCount > 0 ? (int) totalCount : (equipe.getEmployes() != null ? equipe.getEmployes().size() : minStaff);

        // Récupérer les jours fériés de la période
        List<JourFerie> feries = jourFerieRepository.findByDateBetween(debut, fin);
        Set<LocalDate> joursFeries = feries.stream().map(JourFerie::getDate).collect(Collectors.toSet());

        // Récupérer les congés payés approuvés du même mois l'année précédente (N-1) pour la rotation
        LocalDate debutMoisAnPasse = debut.minusYears(1).withDayOfMonth(1);
        LocalDate finMoisAnPasse = debut.minusYears(1).withDayOfMonth(debut.minusYears(1).lengthOfMonth());
        Set<Long> employesAvecCongeAnPasse = demandeRepository.findEmployeIdsAvecCongeApprouveSurPeriode(
                teamId, StatutDemande.APPROUVEE, TypeAbsence.CONGE_PAYE, debutMoisAnPasse, finMoisAnPasse);

        // Demandes déjà approuvées sur la période
        List<Demande> dejaApprouvees = demandeRepository.findByEquipeIdAndStatutAndPeriode(
                teamId, StatutDemande.APPROUVEE, debut, fin);

        // Demandes en attente candidates à l'optimisation
        List<Demande> candidates = demandeRepository.findByEquipeIdAndStatutAndTypeAndPeriode(
                teamId, StatutDemande.EN_ATTENTE, TypeAbsence.CONGE_PAYE, debut, fin);

        // 1. Exécution du pipeline Glouton + Recherche Locale (M5)
        ResultatOptimisation optimisee = optimisationService.optimiserAvecRechercheLocale(
                candidates, dejaApprouvees, totalStaff, minStaff, employesAvecCongeAnPasse, joursFeries);

        // 2. Exécution de l'algorithme FIFO (ordre d'arrivée) pour comparaison
        ResultatOptimisation fifo = optimisationService.optimiserFIFO(
                candidates, dejaApprouvees, totalStaff, minStaff, employesAvecCongeAnPasse, joursFeries);

        // Transformation en DTOs
        List<DemandeOptimiseeItemDto> items = convertirItems(optimisee, employesAvecCongeAnPasse, minStaff, totalStaff);
        List<DemandeOptimiseeItemDto> fifoItems = convertirItems(fifo, employesAvecCongeAnPasse, minStaff, totalStaff);

        int gain = optimisee.valeur() - fifo.valeur();

        return new PlanOptimisationResponseDto(
                teamId,
                debut,
                fin,
                totalStaff,
                minStaff,
                items,
                optimisee.valeur(),
                fifoItems,
                fifo.valeur(),
                gain,
                "Glouton + recherche locale"
        );
    }

    public ValidationPlanResponseDto validerPlan(ValidationPlanRequestDto request) {
        int nbApprouvees = 0;
        int nbRefusees = 0;

        if (request.demandesAccordeesIds() != null) {
            for (Long id : request.demandesAccordeesIds()) {
                Demande d = demandeRepository.findById(id).orElse(null);
                if (d != null && d.getStatut() == StatutDemande.EN_ATTENTE) {
                    d.setStatut(StatutDemande.APPROUVEE);
                    d.setDateDecision(LocalDateTime.now());
                    if (request.commentaire() != null && !request.commentaire().isBlank()) {
                        d.setMotif(request.commentaire());
                    }

                    // Décompter le solde de congés (RG-05)
                    if (d.getType() == TypeAbsence.CONGE_PAYE && d.getEmploye() != null) {
                        Employe emp = d.getEmploye();
                        if (emp.getSoldeConge() != null && d.getDuree() != null) {
                            emp.setSoldeConge(emp.getSoldeConge().subtract(d.getDuree()));
                            employeRepository.save(emp);
                        }
                    }
                    demandeRepository.save(d);
                    enregistrerJournal("PLAN_APPROUVE", d, request.commentaire());
                    notifierDecision(d, StatutDemande.APPROUVEE, request.commentaire());
                    nbApprouvees++;
                }
            }
        }

        if (request.demandesRefuseesIds() != null) {
            for (Long id : request.demandesRefuseesIds()) {
                Demande d = demandeRepository.findById(id).orElse(null);
                if (d != null && d.getStatut() == StatutDemande.EN_ATTENTE) {
                    d.setStatut(StatutDemande.REFUSEE);
                    d.setDateDecision(LocalDateTime.now());
                    d.setMotif("Refusée : respect de l'effectif minimal lors de l'optimisation");
                    demandeRepository.save(d);
                    enregistrerJournal("PLAN_REFUSE", d, d.getMotif());
                    notifierDecision(d, StatutDemande.REFUSEE, d.getMotif());
                    nbRefusees++;
                }
            }
        }

        return new ValidationPlanResponseDto(
                nbApprouvees,
                nbRefusees,
                "Planification validée : " + nbApprouvees + " accordée(s), " + nbRefusees + " refusée(s)."
        );
    }

    /**
     * Scénario 7 (RG-06) : annule une demande approuvée, rétablit le solde de congés payés
     * et relance l'optimisation sur l'équipe et la période libérée.
     */
    public PlanOptimisationResponseDto reoptimiserApresAnnulation(Long demandeAnnuleeId) {
        Demande d = demandeRepository.findById(demandeAnnuleeId)
                .orElseThrow(() -> new IllegalArgumentException("Demande introuvable avec l'ID : " + demandeAnnuleeId));

        if (d.getStatut() == StatutDemande.APPROUVEE) {
            d.setStatut(StatutDemande.ANNULEE);
            d.setDateDecision(LocalDateTime.now());

            if (d.getType() == TypeAbsence.CONGE_PAYE && d.getEmploye() != null) {
                Employe emp = d.getEmploye();
                if (emp.getSoldeConge() != null && d.getDuree() != null) {
                    emp.setSoldeConge(emp.getSoldeConge().add(d.getDuree()));
                    employeRepository.save(emp);
                }
            }
            demandeRepository.save(d);
            enregistrerJournal("ANNULATION_CONGE", d, "Annulation et ré-optimisation ciblée (RG-06)");
            notifierAnnulation(d);
        }

        if (d.getEmploye() == null || d.getEmploye().getEquipe() == null) {
            throw new IllegalStateException("Impossible de ré-optimiser : équipe introuvable pour la demande " + demandeAnnuleeId);
        }
        return planifier(d.getEmploye().getEquipe().getId(), d.getDateDebut(), d.getDateFin());
    }

    private void enregistrerJournal(String action, Demande d, String details) {
        if (journalActionRepository == null || d == null) {
            return;
        }
        journalActionRepository.save(new JournalAction(
                LocalDateTime.now(),
                "MANAGER",
                action,
                d.getReference(),
                details
        ));
    }

    private void notifierDecision(Demande d, StatutDemande statut, String commentaire) {
        if (emailNotificationService != null) {
            emailNotificationService.notifierDecision(d, statut, commentaire);
        }
    }

    /** Scénario 7 : prévient le ou les managers actifs de l'équipe (sauf l'auteur de la demande). */
    private void notifierAnnulation(Demande d) {
        if (emailNotificationService == null || d.getEmploye() == null || d.getEmploye().getEquipe() == null) {
            return;
        }
        for (Employe membre : employeRepository.findByEquipeIdAndActifTrue(d.getEmploye().getEquipe().getId())) {
            if (membre.isManager() && !membre.getId().equals(d.getEmploye().getId())) {
                emailNotificationService.notifierAnnulation(d, membre);
            }
        }
    }

    private List<DemandeOptimiseeItemDto> convertirItems(
            ResultatOptimisation res,
            Set<Long> congeAnPasse,
            int minStaff,
            int totalStaff) {

        List<DemandeOptimiseeItemDto> list = new ArrayList<>();

        for (DemandeScoree d : res.accordees()) {
            list.add(creerItemDto(d, true, congeAnPasse, minStaff, totalStaff));
        }

        for (DemandeScoree d : res.refusees()) {
            list.add(creerItemDto(d, false, congeAnPasse, minStaff, totalStaff));
        }

        return list;
    }

    private DemandeOptimiseeItemDto creerItemDto(
            DemandeScoree d,
            boolean granted,
            Set<Long> congeAnPasse,
            int minStaff,
            int totalStaff) {

        Long empId = d.demande().getEmploye() != null ? d.demande().getEmploye().getId() : null;
        String empNom = d.demande().getEmploye() != null
                ? d.demande().getEmploye().getPrenom() + " " + d.demande().getEmploye().getNom()
                : "Employé";

        boolean rotation = empId != null && !congeAnPasse.contains(empId);
        int valeur = granted ? d.score() * d.joursOuvres() : 0;
        String motif = granted ? null : "Effectif minimal requis non respecté (" + minStaff + "/" + totalStaff + ")";

        return new DemandeOptimiseeItemDto(
                d.demande().getId(),
                empId,
                empNom,
                d.demande().getDateDebut(),
                d.demande().getDateFin(),
                d.joursOuvres(),
                d.score(),
                rotation,
                valeur,
                granted,
                motif
        );
    }
}
