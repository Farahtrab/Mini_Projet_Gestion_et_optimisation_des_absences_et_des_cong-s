package tn.enetcom.gestionabsences.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import tn.enetcom.gestionabsences.entity.Demande;

@Repository
public interface DemandeRepository extends JpaRepository<Demande, Long> {

    // Récupérer toutes les demandes d'un employé
    List<Demande> findByEmployeId(Long employeId);
}
