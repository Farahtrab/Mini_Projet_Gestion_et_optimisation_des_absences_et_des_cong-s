package tn.enetcom.gestionabsences.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.Employe;
import tn.enetcom.gestionabsences.entity.Equipe;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;
import tn.enetcom.gestionabsences.repository.DemandeRepository;
import tn.enetcom.gestionabsences.repository.EmployeRepository;

@Service
@Transactional(readOnly = true)
public class RegleValidationService {

    private final DemandeRepository demandeRepository;
    private final EmployeRepository employeRepository;
    private final JourOuvreService jourOuvreService;

    public RegleValidationService(DemandeRepository demandeRepository,
            EmployeRepository employeRepository,
            JourOuvreService jourOuvreService) {
        this.demandeRepository = demandeRepository;
        this.employeRepository = employeRepository;
        this.jourOuvreService = jourOuvreService;
    }

    /*
     * Règle RG-09 : Vérifier l'effectif minimal d'équipe (Quorum)
     * Pour chaque jour ouvré de la demande, calcule si l'équipe conserve son
     * effectif minimal
     */
    public List<LocalDate> calculerJoursSousEffectif(Demande demande) {
        if (demande == null || demande.getDateDebut() == null || demande.getDateFin() == null) {
            return new ArrayList<>();
        }

        Employe employe = demande.getEmploye();
        if (employe == null || employe.getEquipe() == null) {
            return new ArrayList<>();
        }

        Equipe equipe = employe.getEquipe();
        Integer effectifMinimal = equipe.getEffectifMinimal();
        if (effectifMinimal == null || effectifMinimal <= 0) {
            return new ArrayList<>();
        }

        // 1. Calculer l'effectif total actif de l'équipe
        long effectifTotal = employeRepository.countByEquipeIdAndActifTrue(equipe.getId());
        if (effectifTotal == 0) {
            effectifTotal = employeRepository.findByEquipeId(equipe.getId()).size();
        }

        // 2. Récupérer les demandes déjà APPROUVEE des membres de l'équipe chevauchant
        // la période
        List<Demande> demandesApprouvees = demandeRepository.findDemandesEquipeSurPeriode(
                equipe.getId(),
                StatutDemande.APPROUVEE,
                demande.getDateDebut(),
                demande.getDateFin());

        // 3. Récupérer uniquement les jours ouvrés de la période demandée (sans
        // week-ends ni fériés)
        List<LocalDate> joursOuvres = jourOuvreService.getJoursOuvres(demande.getDateDebut(), demande.getDateFin());

        List<LocalDate> joursCritiques = new ArrayList<>();

        // 4. Analyser jour ouvré par jour ouvré
        for (LocalDate jour : joursOuvres) {
            // Compter combien d'autres employés de l'équipe sont déjà absents ce jour-là
            long nbColleguesAbsents = demandesApprouvees.stream()
                    .filter(d -> d.getEmploye() != null && !d.getEmploye().getId().equals(employe.getId()))
                    .filter(d -> !jour.isBefore(d.getDateDebut()) && !jour.isAfter(d.getDateFin()))
                    .map(d -> d.getEmploye().getId())
                    .distinct()
                    .count();

            // Si cette demande est acceptée, le nombre de présents sera :
            // total de l'équipe - collègues déjà absents - 1 (le demandeur)
            long nbPresents = effectifTotal - nbColleguesAbsents - 1;

            // Règle RG-09 : Alerte si l'équipe passe sous son effectif minimal
            if (nbPresents < effectifMinimal) {
                joursCritiques.add(jour);
            }
        }

        return joursCritiques;
    }

    /*
     * Règle RG-10 : Validation par le supérieur direct (et séparation hiérarchique
     * RG-11).
     * S'assurer que seul le manager attitré de l'équipe (ou les RH) a les droits
     * d'approuver ou refuser la demande.
     */
    public void verifierDroitValidation(Employe validateur, Demande demande) {
        if (validateur == null) {
            throw new IllegalArgumentException("Le validateur est obligatoire.");
        }
        if (demande == null || demande.getEmploye() == null) {
            throw new IllegalArgumentException("La demande ou l'employé demandeur est manquant.");
        }

        Employe demandeur = demande.getEmploye();

        // RG-11 : Interdiction de s'auto-valider
        if (validateur.getId() != null && validateur.getId().equals(demandeur.getId())) {
            throw new IllegalArgumentException("Un collaborateur ne peut pas valider sa propre demande d'absence.");
        }

        // Si le validateur est RH : il a les droits de validation
        if (validateur.isRh()) {
            return;
        }

        // Si le demandeur est Manager : seul les RH peuvent valider sa demande
        if (demandeur.isManager()) {
            throw new IllegalArgumentException(
                    "La demande d'un manager doit obligatoirement être validée par les Ressources Humaines.");
        }

        // Si le validateur n'est pas RH, il doit être Manager
        if (!validateur.isManager()) {
            throw new IllegalArgumentException("Un employé standard n'a pas les droits pour valider une demande.");
        }

        // Le manager doit appartenir à la même équipe que le demandeur
        if (validateur.getEquipe() == null || demandeur.getEquipe() == null ||
                !validateur.getEquipe().getId().equals(demandeur.getEquipe().getId())) {
            throw new IllegalArgumentException("Seul le manager attitré de l'équipe peut valider cette demande.");
        }
    }

    /**
     * Helper renvoyant vrai si le validateur a les droits requis, faux sinon.
     */
    public boolean peutValider(Employe validateur, Demande demande) {
        try {
            verifierDroitValidation(validateur, demande);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * Recherche la période alternative la plus proche de même durée en jours ouvrés
     * respectant l'effectif minimal (RG-09) chaque jour.
     * 
     * @return Optional contenant {"dateDebut", "dateFin"} ou vide si aucune période
     *         n'existe
     */
    public Optional<Map<String, LocalDate>> trouverDatesAlternatives(Demande demande) {
        if (demande == null || demande.getDateDebut() == null || demande.getDateFin() == null
                || demande.getEmploye() == null || demande.getEmploye().getEquipe() == null) {
            return Optional.empty();
        }

        int dureeCible = jourOuvreService.getJoursOuvres(demande.getDateDebut(), demande.getDateFin()).size();
        if (dureeCible <= 0) {
            return Optional.empty();
        }

        LocalDate debutRecherche = demande.getDateDebut().plusDays(1);
        LocalDate finRecherche = demande.getDateDebut().plusDays(60 + dureeCible * 2L);
        List<LocalDate> joursDisponibles = jourOuvreService.getJoursOuvres(debutRecherche, finRecherche);

        // Autres demandes de l'employé, en attente ou approuvées : une période qui les
        // chevauche serait refusée à la saisie (RG-08)
        List<Demande> autresDemandes = demandeRepository.findByEmployeIdAndStatutIn(
                demande.getEmploye().getId(), List.of(StatutDemande.EN_ATTENTE, StatutDemande.APPROUVEE))
                .stream()
                .filter(d -> !d.getId().equals(demande.getId()))
                .toList();

        for (int i = 0; i <= joursDisponibles.size() - dureeCible; i++) {
            LocalDate debutCandidat = joursDisponibles.get(i);
            LocalDate finCandidat = joursDisponibles.get(i + dureeCible - 1);

            boolean chevauche = autresDemandes.stream()
                    .anyMatch(d -> !d.getDateDebut().isAfter(finCandidat) && !d.getDateFin().isBefore(debutCandidat));
            if (chevauche) {
                continue;
            }

            Demande candidate = new Demande();
            candidate.setEmploye(demande.getEmploye());
            candidate.setDateDebut(debutCandidat);
            candidate.setDateFin(finCandidat);

            if (calculerJoursSousEffectif(candidate).isEmpty()) {
                return Optional.of(Map.of("dateDebut", debutCandidat, "dateFin", finCandidat));
            }
        }

        return Optional.empty();
    }
}
