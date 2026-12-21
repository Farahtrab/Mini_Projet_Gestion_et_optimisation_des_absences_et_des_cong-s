package tn.enetcom.gestionabsences.scenarios;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;
import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;
import tn.enetcom.gestionabsences.repository.EmployeRepository;
import tn.enetcom.gestionabsences.repository.ValidationRepository;
import tn.enetcom.gestionabsences.service.SuiviDemandeService;
import tn.enetcom.gestionabsences.service.journal.JournalService;
import tn.enetcom.gestionabsences.service.notification.NotificationService;

/**
 * Sprint 6 (M2) : rejouer le scénario 2 (docs/scenarios.md) à partir de la fin du scénario 1 (solde de Léa 10).
 *
 * Le dépôt et l'annulation par l'écran sont les API du binôme B, absentes de cette branche : la demande est
 * préparée comme au dépôt (SuiviDemandeService de M1 : demandeur, statut, durée recalculée), enregistrée, puis
 * suivie (mail au valideur). L'approbation passe par l'API de validation de la manager.
 *
 * Mails : aucun n'est envoyé (NotificationService simulé). Ils partent normalement après l'enregistrement
 * définitif ; le test déclenche cette étape lui-même, puis tout est annulé (@Transactional).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class Scenario2Test {

    static final String RH = "omar.rh@entreprise.tn";
    static final String MANAGER = "nadia.manager@entreprise.tn";
    static final String LEA = "lea.martin@entreprise.tn";
    static final String KARIM = "karim.trabelsi@entreprise.tn";

    /** Numéro unique des références de demande créées par le test. */
    static final AtomicInteger NUMERO = new AtomicInteger();

    @Autowired MockMvc mvc;
    @Autowired EmployeRepository employes;
    @Autowired ValidationRepository demandes;
    @Autowired SuiviDemandeService suivi;
    @MockitoBean NotificationService mails;
    @MockitoBean JournalService journal;

    @BeforeEach
    void finDuScenario1() {
        assertThat(solde(LEA)).as("base non remise à zéro : solde de départ de Léa").isEqualByComparingTo("10");
        assertThat(solde(KARIM)).as("base non remise à zéro : solde de départ de Karim").isEqualByComparingTo("20");
    }

    private BigDecimal solde(String email) {
        return employes.findByEmailIgnoreCase(email).orElseThrow().getSoldeConge();
    }

    /** Dépôt par le compte connecté, comme le fait l'API de dépôt : préparation, enregistrement, suivi. */
    private Demande depot(String email, String debut, String fin) {
        var d = new Demande("SC2-" + NUMERO.incrementAndGet(), employes.findByEmailIgnoreCase(email).orElseThrow(),
                TypeAbsence.CONGE_PAYE, LocalDate.parse(debut), LocalDate.parse(fin), null, false, null, "Scénario 2");
        suivi.avantCreation(d);
        d = demandes.saveAndFlush(d);
        suivi.apresCreation(d);
        return d;
    }

    /** Déclenche ce qui suit l'enregistrement définitif (mails et journal), comme après un vrai commit. */
    private static void apresEnregistrement() {
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
    }

    @Test
    @WithMockUser(username = LEA, roles = "EMPLOYE")
    @DisplayName("Étapes 1 et 2 : Léa dépose un CP du 9 au 13 août 2027 → 4 jours ; Nadia reçoit un mail")
    void etapes1et2_depotDeLea() {
        var d = depot(LEA, "2027-08-09", "2027-08-13");
        assertThat(d.getDuree()).as("le 13 août est férié").isEqualByComparingTo("4");
        assertThat(d.getStatut()).isEqualTo(StatutDemande.EN_ATTENTE);

        apresEnregistrement();
        verify(mails).demandeRecue(eq(MANAGER), contains("Léa"), contains("9 août 2027"));
        verify(mails, never()).demandeRecue(eq(RH), anyString(), anyString());
    }

    @Test
    @WithMockUser(username = KARIM, roles = "EMPLOYE")
    @DisplayName("Étapes 3 et 5 : Karim dépose un CP du 6 au 10 août 2027 → 3 jours, puis annule ; solde inchangé (20)")
    void etapes3et5_depotPuisAnnulationDeKarim() {
        var d = depot(KARIM, "2027-08-06", "2027-08-10");
        assertThat(d.getDuree()).as("week-end exclu").isEqualByComparingTo("3");

        // Annulation : l'API est celle du binôme B ; le statut est changé ici comme elle le ferait.
        d.setStatut(StatutDemande.ANNULEE);
        demandes.saveAndFlush(d);
        suivi.apresAnnulation(d, StatutDemande.EN_ATTENTE);

        assertThat(demandes.findById(d.getId()).orElseThrow().getStatut()).isEqualTo(StatutDemande.ANNULEE);
        assertThat(solde(KARIM)).as("une demande annulée ne décompte rien").isEqualByComparingTo("20");
    }

    @Test
    @WithMockUser(username = LEA, roles = "EMPLOYE")
    @DisplayName("Étape 4 : Nadia approuve la demande de Léa → Léa reçoit un mail ; solde de Léa 10 → 6")
    void etape4_approbationParNadia() throws Exception {
        var d = depot(LEA, "2027-08-09", "2027-08-13");

        mvc.perform(post("/api/validations/{id}/approuver", d.getId()).with(user(MANAGER).roles("MANAGER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("APPROUVEE"));
        assertThat(solde(LEA)).isEqualByComparingTo("6");

        apresEnregistrement();
        verify(mails).decisionPrise(eq(LEA), eq(true), contains("9 août 2027"), isNull());
    }
}
