package tn.enetcom.gestionabsences.repository;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;

@Repository
public interface DemandeRepository extends JpaRepository<Demande, Long> {

       // Récupérer toutes les demandes d'un employé
       List<Demande> findByEmployeId(Long employeId);

       // Récupérer toutes les demandes d'une équipe avec un statut donné (ex:
       // APPROUVEE)
       List<Demande> findByEmployeEquipeIdAndStatut(Long equipeId, StatutDemande statut);

       // Récupérer les demandes approuvées d'une équipe qui chevauchent une période
       // (RG-09)
       @Query("SELECT d FROM Demande d WHERE d.employe.equipe.id = :equipeId " +
                     "AND d.statut = :statut " +
                     "AND d.dateDebut <= :fin " +
                     "AND d.dateFin >= :debut")
       List<Demande> findDemandesEquipeSurPeriode(
                     @Param("equipeId") Long equipeId,
                     @Param("statut") StatutDemande statut,
                     @Param("debut") LocalDate debut,
                     @Param("fin") LocalDate fin);
}
