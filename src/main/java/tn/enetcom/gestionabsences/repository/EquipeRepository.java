package tn.enetcom.gestionabsences.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import tn.enetcom.gestionabsences.entity.Equipe;

@Repository
public interface EquipeRepository
        extends JpaRepository<Equipe, Long> {

}