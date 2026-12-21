package tn.enetcom.gestionabsences.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.enetcom.gestionabsences.entity.Utilisateur;

public interface UtilisateurRepository extends JpaRepository<Utilisateur, Long> {
    Optional<Utilisateur> findByEmailIgnoreCase(String email);
}