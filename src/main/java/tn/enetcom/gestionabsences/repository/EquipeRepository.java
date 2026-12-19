package tn.enetcom.gestionabsences.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import tn.enetcom.gestionabsences.entity.Equipe;

public interface EquipeRepository extends JpaRepository<Equipe, Long> {

    List<Equipe> findAllByOrderByNomAsc();

    Optional<Equipe> findByNomIgnoreCase(String nom);
}
