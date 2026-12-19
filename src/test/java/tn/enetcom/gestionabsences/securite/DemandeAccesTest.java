package tn.enetcom.gestionabsences.securite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.Employe;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;
import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;
import tn.enetcom.gestionabsences.repository.EmployeRepository;
import tn.enetcom.gestionabsences.repository.ValidationRepository;
import tn.enetcom.gestionabsences.service.SuiviDemandeService;

/**
 * Accès à /api/demandes (M1) : chacun ne voit, ne dépose et n'annule que pour lui-même. Tout est annulé à la fin.
 * Seules les règles d'accès sont vérifiées (403 ou non) : l'API elle-même est celle du binôme B.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class DemandeAccesTest {

    static final String RH = "omar.rh@entreprise.tn";
    static final String MANAGER = "nadia.manager@entreprise.tn";
    static final String LEA = "lea.martin@entreprise.tn";
    static final String PAUL = "paul.dubois@entreprise.tn";

    @Autowired MockMvc mvc;
    @Autowired EmployeRepository employes;
    @Autowired ValidationRepository demandes;
    @Autowired SuiviDemandeService suivi;

    Employe employe(String email) {
        return employes.findByEmailIgnoreCase(email).orElseThrow();
    }

    Demande nouvelleDemandeDeLea() {
        return new Demande("TEST-ACCES-" + System.nanoTime() % 1_000_000, employe(LEA), TypeAbsence.CONGE_PAYE,
                LocalDate.of(2027, 8, 9), LocalDate.of(2027, 8, 13), new BigDecimal("0.5"), false, null, null);
    }

    String urlDemandeDeLea() {
        return "/api/demandes/" + demandes.saveAndFlush(nouvelleDemandeDeLea()).getId();
    }

    boolean interdit(MockHttpServletRequestBuilder requete, String email, String role) throws Exception {
        return mvc.perform(requete.with(user(email).roles(role))).andReturn().getResponse().getStatus() == 403;
    }

    @Test
    @DisplayName("Lecture : l'auteur, son manager et les RH, jamais un collègue")
    void lecture() throws Exception {
        for (String url : new String[] {urlDemandeDeLea(), "/api/demandes/employe/" + employe(LEA).getId()}) {
            mvc.perform(get(url)).andExpect(status().isUnauthorized());
            assertThat(interdit(get(url), LEA, "EMPLOYE")).as("Léa " + url).isFalse();
            assertThat(interdit(get(url), MANAGER, "MANAGER")).as("Nadia " + url).isFalse();
            assertThat(interdit(get(url), RH, "RH")).as("Omar " + url).isFalse();
            assertThat(interdit(get(url), PAUL, "EMPLOYE")).as("Paul " + url).isTrue();
        }
        assertThat(interdit(get("/api/demandes"), PAUL, "EMPLOYE")).isTrue();
        assertThat(interdit(get("/api/demandes"), RH, "RH")).isFalse();
        assertThat(interdit(get("/api/demandes/calculer-duree"), PAUL, "EMPLOYE")).isFalse();
    }

    @Test
    @DisplayName("Annulation : seulement l'auteur")
    void annulation() throws Exception {
        String url = urlDemandeDeLea() + "/annuler";
        assertThat(interdit(patch(url), PAUL, "EMPLOYE")).isTrue();
        assertThat(interdit(patch(url), MANAGER, "MANAGER")).isTrue();
        assertThat(interdit(patch(url), LEA, "EMPLOYE")).isFalse();
    }

    @Test
    @DisplayName("Approuver ou refuser passe seulement par /api/validations")
    void decisionParUnSeulChemin() throws Exception {
        String url = urlDemandeDeLea();
        for (String action : new String[] {"/approuver", "/refuser"}) {
            assertThat(interdit(put(url + action), MANAGER, "MANAGER")).isTrue();
            assertThat(interdit(put(url + action), RH, "RH")).isTrue();
        }
    }

    @Test
    @WithMockUser(username = PAUL, roles = "EMPLOYE")
    @DisplayName("Dépôt : au nom du compte connecté, en attente, durée recalculée, quoi qu'envoie le navigateur")
    void depotParUnEmploye() {
        Demande d = nouvelleDemandeDeLea();
        d.setId(99L);
        d.setStatut(StatutDemande.APPROUVEE);

        suivi.avantCreation(d);

        assertThat(d.getId()).isNull();
        assertThat(d.getEmploye().getEmail()).isEqualTo(PAUL);
        assertThat(d.getStatut()).isEqualTo(StatutDemande.EN_ATTENTE);
        assertThat(d.getDuree()).isEqualByComparingTo("4"); // du 9 au 13 août 2027, le 13 est férié
    }

    @Test
    @WithMockUser(username = RH, roles = "RH")
    @DisplayName("Dépôt par les RH : l'employé choisi est conservé")
    void depotParLesRh() {
        Demande d = nouvelleDemandeDeLea();
        suivi.avantCreation(d);
        assertThat(d.getEmploye().getEmail()).isEqualTo(LEA);
    }
}
