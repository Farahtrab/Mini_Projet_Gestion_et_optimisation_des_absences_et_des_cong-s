
package tn.enetcom.gestionabsences.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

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
                .findByDateBetween(debut, fin)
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
}
