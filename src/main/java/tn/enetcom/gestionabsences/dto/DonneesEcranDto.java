package tn.enetcom.gestionabsences.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Données affichées par les pages (tableau de bord, demandes, calendriers), limitées à ce que le compte
 * connecté a le droit de voir.
 */
public record DonneesEcranDto(
        Long moi,
        List<EquipeEcran> equipes,
        List<EmployeEcran> employes,
        List<JourFerieEcran> joursFeries,
        List<DemandeEcran> demandes,
        int conflits) {

    public record EquipeEcran(Long id, String nom, Integer effectifMinimal) {
    }

    /** solde : null s'il n'est pas visible par le compte connecté. */
    public record EmployeEcran(Long id, String nom, String email, String role, Long equipeId, BigDecimal solde,
            Integer anciennete) {
    }

    public record JourFerieEcran(Long id, LocalDate date, String libelle) {
    }

    /** type = « ABSENT » quand le motif est confidentiel (RG-04) ; la référence du justificatif est alors absente. */
    public record DemandeEcran(Long id, Long employeId, String type, LocalDate debut, LocalDate fin, BigDecimal duree,
            String statut, LocalDateTime depot, LocalDateTime decision, String justificatif, String commentaire) {
    }
}
