package tn.enetcom.gestionabsences.dto;

import java.time.LocalDate;

import tn.enetcom.gestionabsences.entity.JourFerie;

/** Jour férié renvoyé par l'API. */
public record JourFerieDto(Long id, LocalDate date, String libelle) {

    public static JourFerieDto de(JourFerie j) {
        return new JourFerieDto(j.getId(), j.getDate(), j.getLibelle());
    }
}
