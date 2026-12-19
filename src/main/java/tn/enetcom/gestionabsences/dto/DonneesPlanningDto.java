package tn.enetcom.gestionabsences.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Données des écrans de planning, déjà filtrées pour l'employé qui les consulte (RG-04). */
public record DonneesPlanningDto(
        Long utilisateurId,
        List<EquipePlanning> equipes,
        List<EmployePlanning> employes,
        List<FeriePlanning> joursFeries,
        List<AbsencePlanning> absences) {

    public record EquipePlanning(Long id, String nom, Integer effectifMinimal) {
    }

    /** Le solde est null quand l'utilisateur n'a pas le droit de le voir. */
    public record EmployePlanning(Long id, String prenom, String nom, String role, Long equipeId,
            Integer anciennete, BigDecimal solde) {
    }

    public record FeriePlanning(LocalDate date, String libelle) {
    }

    /** Le type vaut "ABSENT" quand le motif est confidentiel pour l'utilisateur. */
    public record AbsencePlanning(Long id, Long employeId, String type, String statut, LocalDate dateDebut,
            LocalDate dateFin, BigDecimal duree, LocalDateTime dateCreation, String commentaireDecision) {
    }
}
