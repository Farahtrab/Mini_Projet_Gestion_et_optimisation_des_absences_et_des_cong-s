package tn.enetcom.gestionabsences.scenarios;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

import tn.enetcom.gestionabsences.entity.enums.StatutDemande;
import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;
import tn.enetcom.gestionabsences.repository.EmployeRepository;
import tn.enetcom.gestionabsences.repository.UtilisateurRepository;
import tn.enetcom.gestionabsences.repository.ValidationRepository;

/**
 * Sprint 6 (M2) : rejouer le scénario 1 (docs/scenarios.md) sur une base remise à zéro.
 * Prérequis : base locale à l'état de départ du scénario 1 (script de remise à zéro, comptes de test importés).
 * Les modifications faites par le test (étape 4) sont annulées à la fin (@Transactional).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class Scenario1Test {

    static final String RH = "omar.rh@entreprise.tn";
    static final String MANAGER = "nadia.manager@entreprise.tn";
    static final String LEA = "lea.martin@entreprise.tn";
    static final String MOT_DE_PASSE_DE_TEST = "password";

    @Autowired MockMvc mvc;
    @Autowired EmployeRepository employes;
    @Autowired ValidationRepository demandes;
    @Autowired UtilisateurRepository utilisateurs;

    @Test
    @DisplayName("Étape 1 : équipe Support (min. 4), Omar RH et les 5 employés avec solde et date d'embauche")
    void etape1_entites() throws Exception {
        mvc.perform(get("/api/equipes").with(user(RH).roles("RH")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.nom == 'Support')].effectifMinimal").value(4))
                .andExpect(jsonPath("$[?(@.nom == 'Support')].nombreEmployes").value(5));

        // email -> { rôle, solde, date d'embauche } du scénario 1
        Map<String, List<Object>> attendus = Map.of(
                RH, List.of("RH", 25.0, "2022-01-15"),
                MANAGER, List.of("MANAGER", 18.0, "2019-01-15"),
                LEA, List.of("EMPLOYE", 10.0, "2025-01-15"),
                "karim.trabelsi@entreprise.tn", List.of("EMPLOYE", 20.0, "2021-01-15"),
                "sonia.dridi@entreprise.tn", List.of("EMPLOYE", 12.0, "2024-01-15"),
                "paul.dubois@entreprise.tn", List.of("EMPLOYE", 5.0, "2026-01-15"));
        var r = mvc.perform(get("/api/employes").with(user(RH).roles("RH")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(6));
        for (var e : attendus.entrySet()) {
            String filtre = "$[?(@.email == '" + e.getKey() + "')]";
            r.andExpect(jsonPath(filtre + ".role").value(e.getValue().get(0)))
                    .andExpect(jsonPath(filtre + ".soldeConge").value(e.getValue().get(1)))
                    .andExpect(jsonPath(filtre + ".dateEmbauche").value(e.getValue().get(2)));
        }
        assertThat(utilisateurs.findByEmailIgnoreCase(RH)).as("compte de connexion d'Omar").isPresent()
                .get().extracting(u -> u.getRole().name()).isEqualTo("RH");
    }

    @Test
    @DisplayName("Étape 2 : jours fériés du 25/07/2027 et du 13/08/2027")
    void etape2_joursFeries() throws Exception {
        mvc.perform(get("/api/jours-feries").with(user(RH).roles("RH")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.date == '2027-07-25')]").exists())
                .andExpect(jsonPath("$[?(@.date == '2027-08-13')]").exists());
    }

    @Test
    @DisplayName("Étape 3 : congés payés approuvés d'août 2026 de Karim (10-14) et de Paul (17-21)")
    void etape3_congesAout2026() {
        verifierCongeAout2026("karim.trabelsi@entreprise.tn", "2026-08-10", "2026-08-14");
        verifierCongeAout2026("paul.dubois@entreprise.tn", "2026-08-17", "2026-08-21");
    }

    private void verifierCongeAout2026(String email, String debut, String fin) {
        var employe = employes.findByEmailIgnoreCase(email).orElseThrow();
        assertThat(demandes.findByEmployeIdOrderByDateCreationDescIdDesc(employe.getId()))
                .as("congé d'août 2026 de " + email)
                .anySatisfy(d -> {
                    assertThat(d.getType()).isEqualTo(TypeAbsence.CONGE_PAYE);
                    assertThat(d.getStatut()).isEqualTo(StatutDemande.APPROUVEE);
                    assertThat(d.getDateDebut()).isEqualTo(LocalDate.parse(debut));
                    assertThat(d.getDateFin()).isEqualTo(LocalDate.parse(fin));
                });
    }

    @Test
    @DisplayName("Étape 4 : modifier le solde de Léa puis le remettre à 10 ; supprimer un jour férié ajouté par erreur")
    void etape4_modificationEtSuppression() throws Exception {
        var lea = employes.findByEmailIgnoreCase(LEA).orElseThrow();
        String json = """
                {"matricule":"EMP-002","nom":"Martin","prenom":"Léa","email":"lea.martin@entreprise.tn",
                 "dateEmbauche":"2025-01-15","soldeConge":%s,"actif":true,"role":"EMPLOYE","equipeId":1}""";
        for (String solde : List.of("12", "10")) {
            mvc.perform(put("/api/employes/{id}", lea.getId()).with(user(RH).roles("RH"))
                    .contentType(MediaType.APPLICATION_JSON).content(json.formatted(solde)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.soldeConge").value(Double.parseDouble(solde)));
        }

        String cree = mvc.perform(post("/api/jours-feries").with(user(RH).roles("RH"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"date\":\"2027-08-14\",\"libelle\":\"Ajouté par erreur\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(cree, "$.id");
        mvc.perform(delete("/api/jours-feries/{id}", id).with(user(RH).roles("RH")))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/jours-feries").with(user(RH).roles("RH")))
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    @DisplayName("Étape 5 : connexion avec chaque rôle ; Léa reçoit « accès refusé » sur un écran manager ou RH")
    void etape5_connexionEtAcces() throws Exception {
        mvc.perform(formLogin("/login").user(RH).password(MOT_DE_PASSE_DE_TEST))
                .andExpect(authenticated().withRoles("RH")).andExpect(redirectedUrl("/pages/employes.html"));
        mvc.perform(formLogin("/login").user(MANAGER).password(MOT_DE_PASSE_DE_TEST))
                .andExpect(authenticated().withRoles("MANAGER")).andExpect(redirectedUrl("/pages/validations.html"));
        mvc.perform(formLogin("/login").user(LEA).password(MOT_DE_PASSE_DE_TEST))
                .andExpect(authenticated().withRoles("EMPLOYE")).andExpect(redirectedUrl("/index.html"));
        mvc.perform(formLogin("/login").user(LEA).password("mauvais"))
                .andExpect(unauthenticated());

        // Écran interdit : redirection vers la page « accès refusé » ; API interdite : 403.
        for (String ecran : List.of("/pages/validations.html", "/pages/optimisation.html",
                "/pages/employes.html", "/pages/journal.html")) {
            mvc.perform(get(ecran).with(user(LEA).roles("EMPLOYE"))).andExpect(redirectedUrl("/acces-refuse.html"));
        }
        mvc.perform(get("/api/validations").with(user(LEA).roles("EMPLOYE"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/employes").with(user(LEA).roles("EMPLOYE"))).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Étape 6 : aucun mot de passe lisible dans la table des utilisateurs (BCrypt)")
    void etape6_motsDePasseChiffres() {
        var comptes = utilisateurs.findAll();
        assertThat(comptes).hasSize(6);
        assertThat(comptes).allSatisfy(u -> {
            assertThat(u.getMotDePasseHash()).matches("\\$2[aby]\\$\\d{2}\\$.{53}");
            assertThat(u.getMotDePasseHash()).doesNotContain(MOT_DE_PASSE_DE_TEST);
        });
    }
}
