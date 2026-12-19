package tn.enetcom.gestionabsences.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import tn.enetcom.gestionabsences.entity.Employe;

@Repository
public interface EmployeRepository extends JpaRepository<Employe, Long> {

    List<Employe> findByEquipeIdAndActifTrue(Long equipeId);

    // Récupérer tous les employés appartenant à une équipe
    List<Employe> findByEquipeId(Long equipeId);

    // Compter l'effectif actif d'une équipe (RG-09 Quorum)
    long countByEquipeIdAndActifTrue(Long equipeId);
}
