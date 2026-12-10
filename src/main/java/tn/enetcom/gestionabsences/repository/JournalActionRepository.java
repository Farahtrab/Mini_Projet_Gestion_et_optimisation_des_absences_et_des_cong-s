package tn.enetcom.gestionabsences.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import tn.enetcom.gestionabsences.entity.JournalAction;

@Repository
public interface JournalActionRepository extends JpaRepository<JournalAction, Long> {
}
