
package tn.enetcom.gestionabsences.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import tn.enetcom.gestionabsences.entity.JourFerie;
import tn.enetcom.gestionabsences.repository.JourFerieRepository;

@Service
public class JourOuvreService {

    private final JourFerieRepository jourFerieRepository;

    public JourOuvreService(
            JourFerieRepository jourFerieRepository) {
        this.jourFerieRepository = jourFerieRepository;
    }

    public int calculerJoursOuvres(
            LocalDate debut,
            LocalDate fin) {

        // Vérifier les dates
        if (debut == null || fin == null) {
            throw new IllegalArgumentException(
                "Les dates de début et de fin sont obligatoires."
            );
        }

        if (fin.isBefore(debut)) {
            throw new IllegalArgumentException(
                "La date de fin doit être après la date de début."
            );
        }

        // Récupérer les jours fériés depuis MySQL
        Set<LocalDate> joursFeries =
            jourFerieRepository
                .findByDateBetweenOrderByDateAsc(debut, fin)
                .stream()
                .map(jourFerie -> jourFerie.getDate())
                .collect(Collectors.toSet());

        int nombreJoursOuvres = 0;

        // Parcourir toutes les dates, début et fin inclus
        LocalDate date = debut;

        while (!date.isAfter(fin)) {

            DayOfWeek jour = date.getDayOfWeek();

            boolean weekend =
                jour == DayOfWeek.SATURDAY ||
                jour == DayOfWeek.SUNDAY;

            boolean ferie = joursFeries.contains(date);

            if (!weekend && !ferie) {
                nombreJoursOuvres++;
            }

            date = date.plusDays(1);
        }

        return nombreJoursOuvres;
    }

    /**
     * Renvoie la liste ordonnée des dates de tous les jours ouvrés entre deux dates (incluses).
     * Exclut automatiquement les samedis, dimanches et jours fériés tunisiens enregistrés en base.
     */
    public List<LocalDate> getJoursOuvres(LocalDate debut, LocalDate fin) {
        if (debut == null || fin == null || fin.isBefore(debut)) {
            return Collections.emptyList();
        }

        Set<LocalDate> joursFeries = jourFerieRepository.findByDateBetweenOrderByDateAsc(debut, fin)
                .stream()
                .map(JourFerie::getDate)
                .collect(Collectors.toSet());

        List<LocalDate> joursOuvres = new ArrayList<>();
        LocalDate date = debut;

        while (!date.isAfter(fin)) {
            DayOfWeek jour = date.getDayOfWeek();
            boolean weekend = (jour == DayOfWeek.SATURDAY || jour == DayOfWeek.SUNDAY);
            boolean ferie = joursFeries.contains(date);

            if (!weekend && !ferie) {
                joursOuvres.add(date);
            }
            date = date.plusDays(1);
        }

        return joursOuvres;
    }
}