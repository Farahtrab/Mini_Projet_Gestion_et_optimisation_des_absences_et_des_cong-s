package tn.enetcom.gestionabsences.scenarios;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;
import tn.enetcom.gestionabsences.repository.EmployeRepository;
import tn.enetcom.gestionabsences.repository.ValidationRepository;

/**
 * Sprint 5 (M2) : rejouer le scénario 6 (docs/scenarios.md) sur une base remise à zéro.
 *
 * Départ : soldes du scénario 1 (Léa 10, Karim 20, Sonia 12, Paul 5).
 * Demandes approuvées par Nadia d'ici la fin du scénario 5 (scénarios 2, 3 et 4) :
 * Léa CP 09-13/08 (4 j, le 13 est férié), Karim CP 26-30/07 (5 j), Sonia CP 28/07-02/08 (4 j),
 * Paul maladie 05-07/07 (3 j, avec justificatif).
 * Les demandes sont créées directement en base (le dépôt est l'API du binôme B, absente de cette branche),
 * puis approuvées par l'API de validation de la manager, qui décompte les soldes.
 *
 * Attendu pour juillet 2027 : 8 j de CP (Karim 5, Sonia 3), 3 j de maladie,
 * taux de 10 % (11 j sur 5 × 22), soldes Karim 15 et Léa 6.
 * Tout est annulé à la fin de chaque test (@Transactional) : la base n'est pas modifiée.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class Scenario6Test {

    static final String RH = "omar.rh@entreprise.tn";
    static final String MANAGER = "nadia.manager@entreprise.tn";
    static final long EQUIPE_SUPPORT = 1L;

    /** Soldes de congé payé du scénario 1. */
    static final Map<String, Integer> SOLDES_DE_DEPART = Map.of(
            "lea.martin@entreprise.tn", 10,
            "karim.trabelsi@entreprise.tn", 20,
            "sonia.dridi@entreprise.tn", 12,
            "paul.dubois@entreprise.tn", 5);

    /** Numéro unique des références de demande créées par le test. */
    static final AtomicInteger NUMERO = new AtomicInteger();

    @Autowired MockMvc mvc;
    @Autowired EmployeRepository employes;
    @Autowired ValidationRepository demandes;

    @BeforeEach
    void finDuScenario5() throws Exception {
        SOLDES_DE_DEPART.forEach((email, solde) -> {
            var employe = employes.findByEmailIgnoreCase(email).orElseThrow();
            employe.setSoldeConge(new BigDecimal(solde).setScale(2)); // deux décimales, comme la colonne solde_conge
            employes.saveAndFlush(employe);
        });
        approuveeParNadia("lea.martin@entreprise.tn", TypeAbsence.CONGE_PAYE, "2027-08-09", "2027-08-13", 4);
        approuveeParNadia("karim.trabelsi@entreprise.tn", TypeAbsence.CONGE_PAYE, "2027-07-26", "2027-07-30", 5);
        approuveeParNadia("sonia.dridi@entreprise.tn", TypeAbsence.CONGE_PAYE, "2027-07-28", "2027-08-02", 4);
        approuveeParNadia("paul.dubois@entreprise.tn", TypeAbsence.MALADIE, "2027-07-05", "2027-07-07", 3);
    }

    /** Demande en attente, puis approuvée par Nadia avec l'API de validation. */
    private void approuveeParNadia(String email, TypeAbsence type, String debut, String fin, int duree)
            throws Exception {
        var employe = employes.findByEmailIgnoreCase(email).orElseThrow();
        boolean justificatif = type == TypeAbsence.MALADIE;
        var d = demandes.saveAndFlush(new Demande("SC6-" + NUMERO.incrementAndGet(), employe, type,
                LocalDate.parse(debut), LocalDate.parse(fin), new BigDecimal(duree), justificatif,
                justificatif ? "CERTIF-SC6" : null, "Scénario 6"));
        // confirmer : le congé de Sonia passe l'équipe sous son effectif minimal (RG-09)
        mvc.perform(post("/api/validations/{id}/approuver", d.getId()).param("confirmer", "true")
                .with(user(MANAGER).roles("MANAGER")).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("APPROUVEE"));
    }

    /** Les chiffres attendus du scénario 6, quel que soit le rôle qui consulte. */
    private static void chiffresDuScenario6(ResultActions r) throws Exception {
        r.andExpect(status().isOk())
                .andExpect(jsonPath("$.mois").value("2027-07"))
                .andExpect(jsonPath("$.joursOuvresDuMois").value(22))
                .andExpect(jsonPath("$.total.effectif").value(5))
                .andExpect(jsonPath("$.total.joursParType.CONGE_PAYE").value(8))
                .andExpect(jsonPath("$.total.joursParType.MALADIE").value(3))
                .andExpect(jsonPath("$.total.joursAbsence").value(11))
                .andExpect(jsonPath("$.total.tauxAbsenteisme").value(10.0));
    }

    @Test
    @DisplayName("Scénario 6 vu par les RH (équipe Support) : 8 j de CP, 3 j de maladie, 10 %")
    void vuParLesRh() throws Exception {
        chiffresDuScenario6(mvc.perform(get("/api/statistiques").param("mois", "2027-07")
                .param("equipeId", String.valueOf(EQUIPE_SUPPORT)).with(user(RH).roles("RH"))));
    }

    @Test
    @DisplayName("Scénario 6 vu par la manager (son équipe) : 8 j de CP, 3 j de maladie, 10 %")
    void vuParLaManager() throws Exception {
        chiffresDuScenario6(mvc.perform(get("/api/statistiques").param("mois", "2027-07")
                .with(user(MANAGER).roles("MANAGER"))));
    }

    @Test
    @DisplayName("Scénario 6 : soldes de CP Karim 15 et Léa 6")
    void tableauDesSoldes() throws Exception {
        mvc.perform(get("/api/statistiques").param("mois", "2027-07").with(user(MANAGER).roles("MANAGER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.soldes.length()").value(5))
                .andExpect(jsonPath("$.soldes[?(@.nom == 'Karim Trabelsi')].soldeConge").value(15.0))
                .andExpect(jsonPath("$.soldes[?(@.nom == 'Léa Martin')].soldeConge").value(6.0));
    }
}
