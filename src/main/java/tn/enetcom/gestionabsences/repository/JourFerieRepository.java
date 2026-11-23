package tn.enetcom.gestionabsences.repository;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import tn.enetcom.gestionabsences.entity.JourFerie;

@Repository
public interface JourFerieRepository
        extends JpaRepository<JourFerie, Long> {
	List<JourFerie> findByDateBetween(
	        LocalDate debut,
	        LocalDate fin
	    );
}

