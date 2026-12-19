package tn.enetcom.gestionabsences.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.enetcom.gestionabsences.entity.JournalAction;
import tn.enetcom.gestionabsences.entity.enums.TypeAction;

public interface JournalActionRepository extends JpaRepository<JournalAction, Long> {

    /** Tout le journal, du plus récent au plus ancien. */
    List<JournalAction> findAllByOrderByDateActionDescIdDesc();

    /** Filtre par employé concerné (demandé par le cahier). */
    List<JournalAction> findByEmployeEmailIgnoreCaseOrderByDateActionDescIdDesc(String employeEmail);

    /** Filtre par type d'action (utile à l'écran de la maquette). */
    List<JournalAction> findByActionOrderByDateActionDescIdDesc(TypeAction action);

    /** Filtre par employé et par type d'action. */
    List<JournalAction> findByEmployeEmailIgnoreCaseAndActionOrderByDateActionDescIdDesc(
            String employeEmail, TypeAction action);

    /** Lignes d'un type dont le détail commence par ce texte, pour ces employés. */
    long countByActionAndDetailStartingWithAndEmployeEmailIn(
            TypeAction action, String debutDetail, List<String> employeEmails);
}
