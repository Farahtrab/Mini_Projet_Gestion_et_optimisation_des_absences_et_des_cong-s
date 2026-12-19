package tn.enetcom.gestionabsences.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import tn.enetcom.gestionabsences.entity.JourFerie;

public interface JourFerieRepository extends JpaRepository<JourFerie, Long> {

    List<JourFerie> findAllByOrderByDateAsc();

    List<JourFerie> findByDateBetweenOrderByDateAsc(LocalDate debut, LocalDate fin);

    Optional<JourFerie> findByDate(LocalDate date);

    /** Jours fériés d'une période (utilisé par le binôme B pour compter les jours ouvrés). */
    List<JourFerie> findByDateBetween(LocalDate debut, LocalDate fin);
}
