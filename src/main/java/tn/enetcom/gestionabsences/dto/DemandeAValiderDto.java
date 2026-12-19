package tn.enetcom.gestionabsences.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Demande en attente affichée sur l'écran de validation du manager.
 * {@code propreDemande} : demande du manager lui-même, qu'il ne peut pas valider.
 * {@code referenceJustificatif} : visible seulement du manager de l'équipe et des RH.
 */
public record DemandeAValiderDto(
        Long id,
        String reference,
        Long employeId,
        String employeNom,
        String type,
        LocalDate dateDebut,
        LocalDate dateFin,
        BigDecimal duree,
        BigDecimal soldeEmploye,
        boolean justificatifFourni,
        String referenceJustificatif,
        String motif,
        LocalDateTime dateCreation,
        boolean propreDemande) {
}
