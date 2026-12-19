package tn.enetcom.gestionabsences.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.enums.Role;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;

/** Accès aux demandes pour l'écran de validation des managers. */
public interface ValidationRepository extends JpaRepository<Demande, Long> {

    /** Demandes d'une équipe dans un statut donné, les plus proches en premier. */
    List<Demande> findByStatutAndEmployeEquipeIdOrderByDateDebutAscIdAsc(StatutDemande statut, Long equipeId);

    /** Toutes les demandes d'un employé, les plus récentes en premier. */
    List<Demande> findByEmployeIdOrderByDateCreationDescIdDesc(Long employeId);

    /**
     * E-mails (en minuscules) des comptes d'un rôle. Requête séparée : les tables utilisateur et
     * employe n'ont pas la même collation MySQL, une comparaison directe entre elles échoue.
     */
    @Query("select lower(u.email) from Utilisateur u where u.role = :role")
    List<String> emailsDesComptes(@Param("role") Role role);

    /** Demandes dans un statut donné des employés dont l'e-mail (en minuscules) est dans la liste. */
    @Query("select d from Demande d where d.statut = :statut and lower(d.employe.email) in :emails order by d.dateDebut, d.id")
    List<Demande> demandesDesEmails(@Param("statut") StatutDemande statut, @Param("emails") List<String> emails);

    /** Vrai si l'e-mail correspond à un compte du rôle donné. */
    @Query("select count(u) > 0 from Utilisateur u where lower(u.email) = lower(:email) and u.role = :role")
    boolean compteAvecRole(@Param("email") String email, @Param("role") Role role);
}
