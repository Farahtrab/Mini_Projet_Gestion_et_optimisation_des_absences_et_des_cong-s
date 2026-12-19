package tn.enetcom.gestionabsences;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import tn.enetcom.gestionabsences.dto.StatistiquesDto.Decisions;
import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;
import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;
import tn.enetcom.gestionabsences.repository.EmployeRepository;
import tn.enetcom.gestionabsences.repository.JournalActionRepository;
import tn.enetcom.gestionabsences.repository.ValidationRepository;
import tn.enetcom.gestionabsences.service.StatistiquesService;
import tn.enetcom.gestionabsences.service.SuiviDemandeService;

/** Statistiques (M1) avec les données du sujet. Base locale du scénario 1 ; tout est annulé à la fin. */
@SpringBootTest
@Transactional
class StatistiquesTest {

    static final String MANAGER = "nadia.manager@entreprise.tn";
    static final String MARQUE = "TEST-STAT";
    static final YearMonth JUILLET = YearMonth.of(2027, 7);

    @Autowired StatistiquesService statistiques;
    @Autowired SuiviDemandeService suivi;
    @Autowired EmployeRepository employes;
    @Autowired ValidationRepository demandes;
    @Autowired JournalActionRepository journal;
    @Autowired PlatformTransactionManager transactions;

    long derniereLigne;

    Demande demande(String email, TypeAbsence type, String debut, String fin, int duree) {
        var employe = employes.findByEmailIgnoreCase(email).orElseThrow();
        boolean justificatif = type != TypeAbsence.CONGE_PAYE;
        return new Demande(MARQUE + System.nanoTime() % 1_000_000, employe, type, LocalDate.parse(debut),
                LocalDate.parse(fin), BigDecimal.valueOf(duree), justificatif, justificatif ? "certificat" : null, null);
    }

    void approuvee(String email, TypeAbsence type, String debut, String fin, int duree) {
        Demande d = demande(email, type, debut, fin, duree);
        d.setStatut(StatutDemande.APPROUVEE);
        demandes.saveAndFlush(d);
    }

    /** Le journal écrit dans sa propre transaction : ses lignes sont retirées après le test. */
    @AfterEach
    void nettoyerLeJournal() {
        if (derniereLigne > 0) {
            var tx = new TransactionTemplate(transactions);
            tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
            tx.executeWithoutResult(s -> journal.findAll().stream()
                    .filter(j -> j.getId() >= derniereLigne).forEach(journal::delete));
        }
    }

    @Test
    @DisplayName("Scénario 6 : juillet 2027 = 8 jours de congé payé, 3 jours de maladie, 10 % d'absence")
    void scenario6() {
        demandes.deleteAll(demandes.findAll());
        approuvee("karim.trabelsi@entreprise.tn", TypeAbsence.CONGE_PAYE, "2027-07-26", "2027-07-30", 5);
        approuvee("sonia.dridi@entreprise.tn", TypeAbsence.CONGE_PAYE, "2027-07-28", "2027-08-02", 4);
        approuvee("paul.dubois@entreprise.tn", TypeAbsence.MALADIE, "2027-07-05", "2027-07-07", 3);

        Demande refusee = demande("karim.trabelsi@entreprise.tn", TypeAbsence.CONGE_PAYE, "2027-07-12", "2027-07-13", 2);
        refusee.setStatut(StatutDemande.REFUSEE);
        demandes.saveAndFlush(refusee);

        var resultat = statistiques.pourManager(MANAGER, JUILLET);

        assertThat(resultat.joursOuvresDuMois()).isEqualTo(22);
        assertThat(resultat.total().effectif()).isEqualTo(5);
        assertThat(resultat.total().joursParType()).containsEntry("CONGE_PAYE", 8).containsEntry("MALADIE", 3);
        assertThat(resultat.total().joursAbsence()).isEqualTo(11);
        assertThat(resultat.total().tauxAbsenteisme()).isEqualTo(10.0);
        assertThat(resultat.total().tauxAcceptation()).isEqualTo(75.0);
        assertThat(resultat.total().decisionsParType())
                .containsEntry("CONGE_PAYE", new Decisions(2, 1))
                .containsEntry("MALADIE", new Decisions(1, 0))
                .containsEntry("CONGE_DECES", new Decisions(0, 0));
    }

    @Test
    @DisplayName("Scénario 3 : la demande de Paul (9 jours pour un solde de 5) compte comme un conflit détecté")
    void conflitALaSaisie() {
        int avant = statistiques.pourManager(MANAGER, JUILLET).total().conflitsDetectes();
        Demande d = demande("paul.dubois@entreprise.tn", TypeAbsence.CONGE_PAYE, "2027-08-09", "2027-08-20", 9);

        suivi.refusALaSaisie(d, "Solde insuffisant");

        // Nouvelle lecture : la ligne a été écrite dans une autre transaction.
        var tx = new TransactionTemplate(transactions);
        tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        int apres = tx.execute(s -> {
            derniereLigne = journal.findAllByOrderByDateActionDescIdDesc().get(0).getId();
            return statistiques.pourManager(MANAGER, JUILLET).total().conflitsDetectes();
        });
        assertThat(apres).isEqualTo(avant + 1);
    }
}
