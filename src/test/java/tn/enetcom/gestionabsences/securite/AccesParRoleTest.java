package tn.enetcom.gestionabsences.securite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;
import tn.enetcom.gestionabsences.repository.EmployeRepository;
import tn.enetcom.gestionabsences.repository.ValidationRepository;

/**
 * Sprint 4 (M2) : vérifier les accès.
 * - Chaque page de la maquette et chaque API est testée avec chaque rôle (et sans connexion).
 * - La référence d'un justificatif n'apparaît jamais pour un collègue.
 * Les erreurs sont toutes rassemblées : un test en échec liste chaque accès incorrect.
 * Base locale du scénario 1 ; tout est annulé à la fin (@Transactional).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AccesParRoleTest {

    static final String RH = "omar.rh@entreprise.tn";
    static final String MANAGER = "nadia.manager@entreprise.tn";
    static final String EMPLOYE = "lea.martin@entreprise.tn";
    static final String COLLEGUE_ABSENT = "karim.trabelsi@entreprise.tn";

    /** Rôle (null = sans connexion) -> compte utilisé. */
    static final Map<String, String> COMPTES = Map.of("EMPLOYE", EMPLOYE, "MANAGER", MANAGER, "RH", RH);
    static final Set<String> TOUS = Set.of("EMPLOYE", "MANAGER", "RH");

    /** Pages de la maquette -> rôles autorisés (mêmes rôles que le menu de la maquette, app.js). */
    static final Map<String, Set<String>> PAGES = Map.ofEntries(
            Map.entry("/index.html", TOUS),
            Map.entry("/pages/dashboard.html", TOUS),
            Map.entry("/pages/nouvelle-demande.html", TOUS),
            Map.entry("/pages/emails.html", TOUS),
            Map.entry("/pages/profil.html", TOUS),
            Map.entry("/pages/mes-demandes.html", Set.of("EMPLOYE", "MANAGER")),
            Map.entry("/pages/mon-calendrier.html", Set.of("EMPLOYE", "MANAGER")),
            Map.entry("/pages/validations.html", Set.of("MANAGER", "RH")),
            Map.entry("/pages/calendrier-equipe.html", TOUS), // scénario 4, étape 4 : un collègue le voit, sans motif
            Map.entry("/pages/statistiques.html", Set.of("MANAGER", "RH")),
            Map.entry("/pages/optimisation.html", Set.of("MANAGER")),
            Map.entry("/pages/employes.html", Set.of("RH")),
            Map.entry("/pages/equipes.html", Set.of("RH")),
            Map.entry("/pages/jours-feries.html", Set.of("RH")),
            Map.entry("/pages/journal.html", Set.of("RH")));

    /** API en lecture -> rôles autorisés. */
    static final Map<String, Set<String>> API_LECTURE = Map.of(
            "/api/me", TOUS,
            "/api/equipes", TOUS,
            "/api/jours-feries", TOUS,
            "/api/employes", Set.of("RH"),
            "/api/journal", Set.of("RH"),
            "/api/validations-rh", Set.of("RH"),
            "/api/validations", Set.of("MANAGER"),
            "/api/validations/mes-demandes", Set.of("MANAGER"));

    /** API d'écriture réservées aux RH (corps invalide : seul le contrôle d'accès compte ici). */
    static final List<String> API_ECRITURE_RH = List.of("/api/equipes", "/api/employes", "/api/jours-feries");

    @Autowired MockMvc mvc;
    @Autowired EmployeRepository employes;
    @Autowired ValidationRepository demandes;

    MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete, String role) {
        return role == null ? requete : requete.with(user(COMPTES.get(role)).roles(role));
    }

    @Test
    @DisplayName("Chaque page de la maquette avec chaque rôle")
    void chaquePageAvecChaqueRole() throws Exception {
        List<String> erreurs = new ArrayList<>();
        for (var page : PAGES.entrySet()) {
            // Sans connexion : renvoyé vers la page de connexion.
            var anonyme = mvc.perform(get(page.getKey()).accept(MediaType.TEXT_HTML)).andReturn().getResponse();
            if (!"/login.html".equals(anonyme.getRedirectedUrl())) {
                erreurs.add("sans connexion " + page.getKey() + " -> " + resume(anonyme));
            }
            for (String role : TOUS) {
                var reponse = mvc.perform(comme(get(page.getKey()).accept(MediaType.TEXT_HTML), role)).andReturn().getResponse();
                boolean autorise = page.getValue().contains(role);
                boolean ok = autorise
                        ? reponse.getStatus() == 200 && reponse.getContentAsString().contains("/js/app.js")
                        : "/acces-refuse.html".equals(reponse.getRedirectedUrl());
                if (!ok) {
                    erreurs.add(role + " " + page.getKey() + " attendu " + (autorise ? "200" : "accès refusé") + " -> " + resume(reponse));
                }
            }
        }
        assertThat(erreurs).as("accès incorrects aux pages").isEmpty();
    }

    @Test
    @DisplayName("Chaque API avec chaque rôle")
    void chaqueApiAvecChaqueRole() throws Exception {
        List<String> erreurs = new ArrayList<>();
        for (var api : API_LECTURE.entrySet()) {
            var anonyme = mvc.perform(get(api.getKey())).andReturn().getResponse();
            if (anonyme.getStatus() != 401) {
                erreurs.add("sans connexion GET " + api.getKey() + " attendu 401 -> " + resume(anonyme));
            }
            for (String role : TOUS) {
                int attendu = api.getValue().contains(role) ? 200 : 403;
                var reponse = mvc.perform(comme(get(api.getKey()), role)).andReturn().getResponse();
                if (reponse.getStatus() != attendu) {
                    erreurs.add(role + " GET " + api.getKey() + " attendu " + attendu + " -> " + resume(reponse));
                }
            }
        }
        for (String url : API_ECRITURE_RH) {
            for (String role : List.of("EMPLOYE", "MANAGER")) {
                var reponse = mvc.perform(comme(post(url).contentType(MediaType.APPLICATION_JSON).content("{}"), role))
                        .andReturn().getResponse();
                if (reponse.getStatus() != 403) {
                    erreurs.add(role + " POST " + url + " attendu 403 -> " + resume(reponse));
                }
            }
        }
        assertThat(erreurs).as("accès incorrects aux API").isEmpty();
    }

    @Test
    @DisplayName("La référence du justificatif n'apparaît jamais pour un collègue")
    void laReferenceDuJustificatifResteConfidentielle() throws Exception {
        String reference = "CERTIF-CONFIDENTIEL-" + System.nanoTime() % 1_000_000;
        var karim = employes.findByEmailIgnoreCase(COLLEGUE_ABSENT).orElseThrow();
        demandes.saveAndFlush(new Demande("TEST-JUSTIF-" + System.nanoTime() % 1_000_000, karim, TypeAbsence.MALADIE,
                LocalDate.of(2027, 9, 20), LocalDate.of(2027, 9, 21), new BigDecimal("2"), true, reference,
                "Arrêt maladie"));

        // Léa, collègue de Karim : aucune réponse qu'elle peut obtenir ne contient la référence.
        List<String> fuites = new ArrayList<>();
        for (String url : API_LECTURE.keySet()) {
            var reponse = mvc.perform(get(url).with(user(EMPLOYE).roles("EMPLOYE"))).andReturn().getResponse();
            if (reponse.getContentAsString().contains(reference)) {
                fuites.add(url + " (" + reponse.getStatus() + ")");
            }
        }
        assertThat(fuites).as("référence visible par une collègue").isEmpty();

        // Le manager de l'équipe la voit, pour valider la demande.
        String vueManager = mvc.perform(get("/api/validations").with(user(MANAGER).roles("MANAGER")))
                .andReturn().getResponse().getContentAsString();
        assertThat(vueManager).contains(reference);
    }

    private static String resume(MockHttpServletResponse r) {
        return r.getStatus() + (r.getRedirectedUrl() != null ? " vers " + r.getRedirectedUrl() : "");
    }
}
