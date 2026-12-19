package tn.enetcom.gestionabsences;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.JournalAction;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;
import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;
import tn.enetcom.gestionabsences.entity.enums.TypeAction;
import tn.enetcom.gestionabsences.repository.EmployeRepository;
import tn.enetcom.gestionabsences.repository.JournalActionRepository;
import tn.enetcom.gestionabsences.service.SuiviDemandeService;
import tn.enetcom.gestionabsences.service.notification.NotificationService;

/** Suivi des demandes (M1) : bon destinataire et bonne trace. Aucun mail n'est envoyé ; les traces sont retirées à la fin. */
@SpringBootTest
class SuiviDemandeTest {

    static final String RH = "omar.rh@entreprise.tn";
    static final String MANAGER = "nadia.manager@entreprise.tn";
    static final String LEA = "lea.martin@entreprise.tn";
    static final String DATES = "Congé payé du 9 août 2027 au 13 août 2027 (4 jour(s))";

    @Autowired SuiviDemandeService suivi;
    @Autowired EmployeRepository employes;
    @Autowired JournalActionRepository journal;
    @MockitoBean NotificationService mails;

    long derniereLigne;

    @BeforeEach
    void noterLaDerniereLigne() {
        derniereLigne = journal.findAll().stream().mapToLong(JournalAction::getId).max().orElse(0);
    }

    @AfterEach
    void nettoyerLeJournal() {
        journal.deleteAll(journal.findAll().stream().filter(j -> j.getId() > derniereLigne).toList());
    }

    Demande demandeDe(String email) {
        return new Demande("TEST-SUIVI", employes.findByEmailIgnoreCase(email).orElseThrow(), TypeAbsence.CONGE_PAYE,
                LocalDate.of(2027, 8, 9), LocalDate.of(2027, 8, 13), new BigDecimal("4"), false, null, null);
    }

    void verifierTrace(TypeAction action, String auteur, String employe, String detail) {
        var lignes = journal.findAll().stream().filter(j -> j.getId() > derniereLigne).toList();
        assertThat(lignes).hasSize(1);
        assertThat(lignes.get(0).getAction()).isEqualTo(action);
        assertThat(lignes.get(0).getAuteurEmail()).isEqualTo(auteur);
        assertThat(lignes.get(0).getEmployeEmail()).isEqualTo(employe);
        assertThat(lignes.get(0).getDetail()).isEqualTo(detail);
    }

    @Test
    @WithMockUser(username = LEA, roles = "EMPLOYE")
    @DisplayName("Dépôt de Léa : mail à Nadia seulement, trace CREATION")
    void depot() {
        suivi.apresCreation(demandeDe(LEA));
        verify(mails).demandeRecue(eq(MANAGER), contains("Léa"), eq(DATES));
        verifyNoMoreInteractions(mails);
        verifierTrace(TypeAction.CREATION, LEA, LEA, "Demande déposée : " + DATES);
    }

    @Test
    @WithMockUser(username = MANAGER, roles = "MANAGER")
    @DisplayName("Dépôt de Nadia : mail aux RH, pas à elle-même")
    void depotDuManager() {
        suivi.apresCreation(demandeDe(MANAGER));
        verify(mails).demandeRecue(eq(RH), anyString(), eq(DATES));
        verifyNoMoreInteractions(mails);
    }

    @Test
    @WithMockUser(username = LEA, roles = "EMPLOYE")
    @DisplayName("Annulation de Léa : mail à Nadia, trace ANNULATION")
    void annulation() {
        suivi.apresAnnulation(demandeDe(LEA), StatutDemande.APPROUVEE);
        verify(mails).demandeAnnulee(eq(MANAGER), contains("Léa"), eq(DATES));
        verifierTrace(TypeAction.ANNULATION, LEA, LEA, "APPROUVEE -> ANNULEE : " + DATES);
    }

    @Test
    @WithMockUser(username = MANAGER, roles = "MANAGER")
    @DisplayName("Plan d'optimisation : mail de refus à Léa avec le motif, trace OPTIMISATION")
    void optimisation() {
        suivi.apresOptimisation(demandeDe(LEA), false, "Effectif minimal");
        verify(mails).decisionPrise(LEA, false, DATES, "Effectif minimal");
        verifierTrace(TypeAction.OPTIMISATION, MANAGER, LEA,
                "Plan validé, demande refusée : " + DATES + ". Motif : Effectif minimal");
    }
}
