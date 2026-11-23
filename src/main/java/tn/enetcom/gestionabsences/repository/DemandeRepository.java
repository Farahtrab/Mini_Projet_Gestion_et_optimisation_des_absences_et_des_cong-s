package tn.enetcom.gestionabsences.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import tn.enetcom.gestionabsences.entity.Demande;

@Repository
public interface DemandeRepository extends JpaRepository<Demande, Long> {
}
