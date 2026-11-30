package tn.enetcom.gestionabsences.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import tn.enetcom.gestionabsences.entity.Employe;

@Repository
public interface EmployeRepository extends JpaRepository<Employe, Long> {

    List<Employe> findByEquipeIdAndActifTrue(Long equipeId);

    long countByEquipeIdAndActifTrue(Long equipeId);
}
