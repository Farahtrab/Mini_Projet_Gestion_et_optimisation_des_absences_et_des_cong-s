package tn.enetcom.gestionabsences.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import tn.enetcom.gestionabsences.entity.Employe;

public interface EmployeRepository extends JpaRepository<Employe, Long> {

    List<Employe> findAllByOrderByNomAscPrenomAsc();

    List<Employe> findByEquipeIdOrderByNomAscPrenomAsc(Long equipeId);

    Optional<Employe> findByEmailIgnoreCase(String email);

    Optional<Employe> findByMatriculeIgnoreCase(String matricule);

    long countByEquipeId(Long equipeId);
}
