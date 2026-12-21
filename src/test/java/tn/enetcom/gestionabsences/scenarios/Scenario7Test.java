package tn.enetcom.gestionabsences.scenarios;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.jayway.jsonpath.JsonPath;

import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;
import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;
import tn.enetcom.gestionabsences.repository.EmployeRepository;
import tn.enetcom.gestionabsences.repository.ValidationRepository;
import tn.enetcom.gestionabsences.service.journal.JournalService;
import tn.enetcom.gestionabsences.service.notification.NotificationService;

/**
 * Sprint 5 (M2) : rejouer le scénario 7 (sujet) sur la version fusionnée des trois binômes.
 *
 * Départ, fin du scénario 6 : soldes du scénario 1, Karim en congé du 26 au 30 juillet et Léa du 9 au 13 août
 * 2027, approuvés par Nadia (Karim 15, Léa 6).
 * 1. Léa annule sa demande approuvée : solde 6 → 10, statut annulée, retirée du calendrier, mail à Nadia.
 * 2. Karim dépose un congé payé du 23 au 27 août 2027.
 * 3. Nadia relance l'optimisation sur cette semaine : seule cette semaine est recalculée, Karim est accordé
 *    (aucun conflit) et le calendrier est mis à jour.
 *
 * Aucun mail n'est envoyé (NotificationService simulé) ; tout est annulé à la fin (@Transactional).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class Scenario7Test {

    static final String MANAGER = "nadia.manager@entreprise.tn";
    static final String LEA = "lea.martin@entreprise.tn";
    static final String KARIM = "karim.trabelsi@entreprise.tn";
    static final long EQUIPE_SUPPORT = 1L;
    static final AtomicInteger NUMERO = new AtomicInteger();

    static final Map<String, Integer> SOLDES_DE_DEPART = Map.of(
            LEA, 10, KARIM, 20, "sonia.dridi@entreprise.tn", 12, "paul.dubois@entreprise.tn", 5);

    @Autowired MockMvc mvc;
    @Autowired EmployeRepository employes;
    @Autowired ValidationRepository demandes;
    @MockitoBean NotificationService mails;
    @MockitoBean JournalService journal;

    Long congeLea;
    Long congeKarimJuillet;

    @BeforeEach
    void finDuScenario6() throws Exception {
        SOLDES_DE_DEPART.forEach((email, solde) -> {
            var e = employes.findByEmailIgnoreCase(email).orElseThrow();
            e.setSoldeConge(new BigDecimal(solde).setScale(2));
            employes.saveAndFlush(e);
        });
        congeKarimJuillet = approuveeParNadia(KARIM, "2027-07-26", "2027-07-30", 5);
        congeLea = approuveeParNadia(LEA, "2027-08-09", "2027-08-13", 4);
        assertThat(solde(KARIM)).isEqualByComparingTo("15");
        assertThat(solde(LEA)).isEqualByComparingTo("6");
    }

    private Long approuveeParNadia(String email, String debut, String fin, int duree) throws Exception {
        var d = demandes.saveAndFlush(new Demande("SC7-" + NUMERO.incrementAndGet(),
                employes.findByEmailIgnoreCase(email).orElseThrow(), TypeAbsence.CONGE_PAYE,
                LocalDate.parse(debut), LocalDate.parse(fin), new BigDecimal(duree), false, null, "Scénario 7"));
        mvc.perform(post("/api/validations/{id}/approuver", d.getId()).with(user(MANAGER).roles("MANAGER")))
                .andExpect(status().isOk());
        return d.getId();
    }

    private BigDecimal solde(String email) {
        return employes.findByEmailIgnoreCase(email).orElseThrow().getSoldeConge();
    }

    private StatutDemande statut(Long id) {
        return demandes.findById(id).orElseThrow().getStatut();
    }

    /** Identifiants des absences affichées dans le calendrier de l'équipe Support. */
    private List<Integer> calendrier() throws Exception {
        String json = mvc.perform(get("/api/calendar/events").param("teamId", String.valueOf(EQUIPE_SUPPORT))
                .with(user(MANAGER).roles("MANAGER"))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$[*].id");
    }

    private String titreDansLeCalendrier(Long id) throws Exception {
        String json = mvc.perform(get("/api/calendar/events").param("teamId", String.valueOf(EQUIPE_SUPPORT))
                .with(user(MANAGER).roles("MANAGER"))).andReturn().getResponse().getContentAsString();
        List<String> titres = JsonPath.read(json, "$[?(@.id == " + id + ")].title");
        return titres.isEmpty() ? null : titres.get(0);
    }

    private void leaAnnule() throws Exception {
        mvc.perform(patch("/api/demandes/{id}/annuler", congeLea).with(user(LEA).roles("EMPLOYE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("ANNULEE"));
    }

    /** Déclenche ce qui suit l'enregistrement définitif (mails et journal), comme après un vrai commit. */
    private static void apresEnregistrement() {
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
    }

    @Test
    @DisplayName("Étape 1 : Léa annule → solde 6 → 10, statut annulée, retirée du calendrier, mail à Nadia")
    void etape1_annulationParLea() throws Exception {
        assertThat(calendrier()).contains(congeLea.intValue());

        leaAnnule();

        assertThat(statut(congeLea)).isEqualTo(StatutDemande.ANNULEE);
        assertThat(solde(LEA)).isEqualByComparingTo("10");
        assertThat(calendrier()).as("calendrier actif").doesNotContain(congeLea.intValue())
                .contains(congeKarimJuillet.intValue());
        apresEnregistrement();
        verify(mails).demandeAnnulee(eq(MANAGER), contains("Léa"), anyString());
    }

    @Test
    @DisplayName("Étapes 2 et 3 : Karim dépose du 23 au 27 août, Nadia ré-optimise la semaine → Karim accordé")
    void etapes2et3_depotDeKarimEtReoptimisation() throws Exception {
        leaAnnule();

        // 2. Dépôt par Karim (5 jours ouvrés)
        String cree = mvc.perform(post("/api/demandes").with(user(KARIM).roles("EMPLOYE"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"type\":\"CONGE_PAYE\",\"dateDebut\":\"2027-08-23\",\"dateFin\":\"2027-08-27\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.statut").value("EN_ATTENTE"))
                .andExpect(jsonPath("$.duree").value(5))
                .andReturn().getResponse().getContentAsString();
        Long congeKarimAout = ((Number) JsonPath.read(cree, "$.id")).longValue();

        // 3. Ré-optimisation de la seule semaine du 23 au 27 août
        String plan = mvc.perform(get("/api/optimisation/apercu").param("teamId", String.valueOf(EQUIPE_SUPPORT))
                .param("debut", "2027-08-23").param("fin", "2027-08-27").with(user(MANAGER).roles("MANAGER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dateDebut").value("2027-08-23"))
                .andExpect(jsonPath("$.dateFin").value("2027-08-27"))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].demandeId").value(congeKarimAout))
                .andExpect(jsonPath("$.items[0].granted").value(true))
                .andExpect(jsonPath("$.items[0].score").value(6))
                .andExpect(jsonPath("$.valeurOptimisee").value(30))
                .andReturn().getResponse().getContentAsString();
        assertThat(plan).isNotBlank();

        mvc.perform(post("/api/optimisation/valider").with(user(MANAGER).roles("MANAGER"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"demandesAccordeesIds\":[" + congeKarimAout + "],\"demandesRefuseesIds\":[]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nbApprouvees").value(1))
                .andExpect(jsonPath("$.nbRefusees").value(0));

        assertThat(statut(congeKarimAout)).as("Karim accordé").isEqualTo(StatutDemande.APPROUVEE);
        assertThat(statut(congeKarimJuillet)).as("autre semaine intacte").isEqualTo(StatutDemande.APPROUVEE);
        assertThat(statut(congeLea)).as("autre semaine intacte").isEqualTo(StatutDemande.ANNULEE);
        assertThat(titreDansLeCalendrier(congeKarimAout)).as("calendrier mis à jour")
                .startsWith("✔ Karim").doesNotContain("en attente");
    }
}
