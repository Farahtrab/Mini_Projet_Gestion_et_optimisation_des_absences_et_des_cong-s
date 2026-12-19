package tn.enetcom.gestionabsences.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;
import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;

@Repository
public interface DemandeRepository extends JpaRepository<Demande, Long> {

    @Query("SELECT d FROM Demande d JOIN FETCH d.employe WHERE d.statut IN :statuts ORDER BY d.dateDebut, d.id")
    List<Demande> findAvecEmployeByStatutIn(@Param("statuts") List<StatutDemande> statuts);

    @Query("SELECT d FROM Demande d JOIN FETCH d.employe e WHERE e.equipe.id = :equipeId AND d.statut IN :statuts ORDER BY d.dateDebut, d.id")
    List<Demande> findAvecEmployeByEquipeIdAndStatutIn(
            @Param("equipeId") Long equipeId,
            @Param("statuts") List<StatutDemande> statuts);

    @Query("SELECT d FROM Demande d WHERE d.employe.equipe.id = :equipeId AND d.statut = :statut AND d.dateDebut <= :fin AND d.dateFin >= :debut ORDER BY d.dateCreation ASC")
    List<Demande> findByEquipeIdAndStatutAndPeriode(
            @Param("equipeId") Long equipeId,
            @Param("statut") StatutDemande statut,
            @Param("debut") LocalDate debut,
            @Param("fin") LocalDate fin);

    // Récupérer toutes les demandes d'un employé
    List<Demande> findByEmployeId(Long employeId);

    List<Demande> findByEmployeIdAndStatutIn(Long employeId, List<StatutDemande> statuts);

    // Récupérer toutes les demandes d'une équipe avec un statut donné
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

    @Query("SELECT d FROM Demande d WHERE d.employe.equipe.id = :equipeId AND d.statut = :statut AND d.type = :type AND d.dateDebut <= :fin AND d.dateFin >= :debut ORDER BY d.dateCreation ASC")
    List<Demande> findByEquipeIdAndStatutAndTypeAndPeriode(
            @Param("equipeId") Long equipeId,
            @Param("statut") StatutDemande statut,
            @Param("type") TypeAbsence type,
            @Param("debut") LocalDate debut,
            @Param("fin") LocalDate fin);

    @Query("SELECT DISTINCT d.employe.id FROM Demande d WHERE d.employe.equipe.id = :equipeId AND d.statut = :statut AND d.type = :type AND d.dateDebut <= :fin AND d.dateFin >= :debut")
    Set<Long> findEmployeIdsAvecCongeApprouveSurPeriode(
            @Param("equipeId") Long equipeId,
            @Param("statut") StatutDemande statut,
            @Param("type") TypeAbsence type,
            @Param("debut") LocalDate debut,
            @Param("fin") LocalDate fin);
}
