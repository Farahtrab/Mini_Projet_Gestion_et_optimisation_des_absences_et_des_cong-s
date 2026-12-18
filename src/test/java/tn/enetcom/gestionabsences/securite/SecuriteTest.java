package tn.enetcom.gestionabsences.securite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.JournalAction;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;
import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;
import tn.enetcom.gestionabsences.entity.enums.TypeAction;
import tn.enetcom.gestionabsences.repository.EmployeRepository;
import tn.enetcom.gestionabsences.repository.JournalActionRepository;
import tn.enetcom.gestionabsences.repository.UtilisateurRepository;
import tn.enetcom.gestionabsences.repository.ValidationRepository;

/**
 * Tests de sécurité : accès aux écrans et aux API selon le rôle, mots de passe hachés,
 * règle « un manager ne valide pas sa propre demande », journal réservé aux RH.
 *
 * Ils utilisent la base locale (comptes et données du scénario 1). Chaque test est annulé
 * à la fin (@Transactional) : la base n'est pas modifiée. Le journal de M1 écrit dans sa propre
 * transaction (REQUIRES_NEW) : les lignes tracées pendant un test sont supprimées après le test.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SecuriteTest {

    static final String RH = "omar.rh@entreprise.tn";
    static final String MANAGER = "nadia.manager@entreprise.tn";
    static final String EMPLOYE = "lea.martin@entreprise.tn";

    @Autowired MockMvc mvc;
    @Autowired UtilisateurRepository utilisateurs;
    @Autowired EmployeRepository employes;
    @Autowired ValidationRepository demandes;
    @Autowired JournalActionRepository journal;
    @Autowired PlatformTransactionManager transactions;

    /** Demandes créées par le test : leurs lignes de journal sont supprimées après le test. */
    final List<Long> demandesCreees = new ArrayList<>();

    /** Crée une demande en attente pour l'employé donné (annulée à la fin du test). */
    Demande demandeEnAttente(String email) {
        var employe = employes.findByEmailIgnoreCase(email).orElseThrow();
        var d = new Demande("TEST-SECU-" + System.nanoTime() % 1_000_000, employe, TypeAbsence.CONGE_PAYE,
                LocalDate.of(2027, 9, 20), LocalDate.of(2027, 9, 20), BigDecimal.ONE, false, null, null);
        d = demandes.saveAndFlush(d);
        demandesCreees.add(d.getId());
        return d;
    }

    /** Exécute hors de la transaction du test (pour voir et nettoyer ce que le journal a écrit). */
    <T> T horsTransactionDuTest(java.util.function.Supplier<T> action) {
        var tx = new TransactionTemplate(transactions);
        tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        return tx.execute(status -> action.get());
    }

    @AfterEach
    void nettoyerLeJournal() {
        horsTransactionDuTest(() -> {
            journal.findAll().stream().filter(j -> demandesCreees.contains(j.getDemandeId())).forEach(journal::delete);
            return null;
        });
    }

    @Nested
    @DisplayName("Sans connexion")
    class Anonyme {

        @Test
        void lesEcransRedirigentVersLaConnexion() throws Exception {
            // Un navigateur demande du HTML : il est renvoyé vers la page de connexion.
            mvc.perform(get("/pages/journal.html").accept(MediaType.TEXT_HTML)).andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/login.html"));
            mvc.perform(get("/pages/validations.html").accept(MediaType.TEXT_HTML)).andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/login.html"));
        }

        @Test
        void lesApiRepondent401() throws Exception {
            for (String url : new String[] {"/api/journal", "/api/employes", "/api/equipes",
                    "/api/validations", "/api/validations-rh"}) {
                mvc.perform(get(url)).andExpect(status().isUnauthorized());
            }
        }

        @Test
        void laPageDeConnexionResteAccessible() throws Exception {
            mvc.perform(get("/login.html")).andExpect(status().isOk());
        }
    }

    @Nested
    @DisplayName("Connexion et mots de passe")
    class Connexion {

        @Test
        void aucunMotDePasseLisibleEnBase() {
            var comptes = utilisateurs.findAll();
            assertThat(comptes).isNotEmpty();
            assertThat(comptes).allSatisfy(u -> {
                assertThat(u.getMotDePasseHash()).as("hash BCrypt de " + u.getEmail()).matches("^\\$2[aby]\\$\\d{2}\\$.{53}$");
                assertThat(u.getMotDePasseHash()).isNotEqualTo("password");
            });
        }

        @Test
        void chaqueRoleArriveSurSonEcran() throws Exception {
            mvc.perform(formLogin("/login").user(RH).password("password")).andExpect(redirectedUrl("/pages/employes.html"));
            mvc.perform(formLogin("/login").user(MANAGER).password("password")).andExpect(redirectedUrl("/pages/validations.html"));
            mvc.perform(formLogin("/login").user(EMPLOYE).password("password")).andExpect(redirectedUrl("/index.html"));
        }

        @Test
        void mauvaisMotDePasseRefuse() throws Exception {
            mvc.perform(formLogin("/login").user(RH).password("mauvais")).andExpect(redirectedUrl("/login.html?error"));
            mvc.perform(formLogin("/login").user("inconnu@entreprise.tn").password("password"))
                    .andExpect(redirectedUrl("/login.html?error"));
        }
    }

    @Nested
    @DisplayName("Employé (Léa)")
    @WithUserDetails(EMPLOYE)
    class Employe {

        @Test
        void neVoitPasLesEcransManagerEtRh() throws Exception {
            mvc.perform(get("/pages/employes.html")).andExpect(redirectedUrl("/acces-refuse.html"));
            mvc.perform(get("/pages/validations.html")).andExpect(redirectedUrl("/acces-refuse.html"));
            mvc.perform(get("/pages/journal.html")).andExpect(redirectedUrl("/acces-refuse.html"));
        }

        @Test
        void lesApiManagerEtRhRepondent403() throws Exception {
            for (String url : new String[] {"/api/journal", "/api/employes", "/api/validations", "/api/validations-rh"}) {
                mvc.perform(get(url)).andExpect(status().isForbidden());
            }
            mvc.perform(post("/api/equipes").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"nom\":\"Pirate\",\"effectifMinimal\":1}")).andExpect(status().isForbidden());
        }

        @Test
        void nePeutPasApprouverUneDemande() throws Exception {
            Demande d = demandeEnAttente("karim.trabelsi@entreprise.tn");
            mvc.perform(post("/api/validations/" + d.getId() + "/approuver")).andExpect(status().isForbidden());
            assertThat(demandes.findById(d.getId()).orElseThrow().getStatut()).isEqualTo(StatutDemande.EN_ATTENTE);
        }
    }

    @Nested
    @DisplayName("Manager (Nadia)")
    @WithUserDetails(MANAGER)
    class Manager {

        @Test
        void accedeASonEcranMaisPasACeluiDesRh() throws Exception {
            mvc.perform(get("/api/validations")).andExpect(status().isOk());
            mvc.perform(get("/pages/journal.html")).andExpect(redirectedUrl("/acces-refuse.html"));
            for (String url : new String[] {"/api/journal", "/api/employes", "/api/validations-rh"}) {
                mvc.perform(get(url)).andExpect(status().isForbidden());
            }
        }

        @Test
        void nePeutPasValiderSaPropreDemande() throws Exception {
            Demande d = demandeEnAttente(MANAGER);
            mvc.perform(post("/api/validations/" + d.getId() + "/approuver")).andExpect(status().isForbidden());
            mvc.perform(post("/api/validations/" + d.getId() + "/refuser").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"motif\":\"test\"}")).andExpect(status().isForbidden());
            assertThat(demandes.findById(d.getId()).orElseThrow().getStatut()).isEqualTo(StatutDemande.EN_ATTENTE);
        }

        @Test
        void nePeutPasValiderUneDemandeDUneAutreEquipe() throws Exception {
            Demande d = demandeEnAttente(RH); // Omar est dans l'équipe Ressources Humaines
            mvc.perform(post("/api/validations/" + d.getId() + "/approuver")).andExpect(status().isForbidden());
        }

        @Test
        void approuveUneDemandeDeSonEquipe() throws Exception {
            Demande d = demandeEnAttente(EMPLOYE);
            mvc.perform(post("/api/validations/" + d.getId() + "/approuver")).andExpect(status().isOk())
                    .andExpect(jsonPath("$.statut").value("APPROUVEE"));
        }
    }

    @Nested
    @DisplayName("RH (Omar)")
    @WithUserDetails(RH)
    class Rh {

        @Test
        void accedeAuJournalEtASonEcran() throws Exception {
            mvc.perform(get("/pages/journal.html")).andExpect(status().isOk());
            mvc.perform(get("/api/journal")).andExpect(status().isOk());
        }

        @Test
        void nUtilisePasLesApiDuManager() throws Exception {
            mvc.perform(get("/api/validations")).andExpect(status().isForbidden());
        }

        @Test
        void valideLaDemandeDuManager() throws Exception {
            // La ligne du journal et le mail (M1) partent après le commit : ce test, annulé à la fin, ne les déclenche pas.
            Demande d = demandeEnAttente(MANAGER);
            mvc.perform(post("/api/validations-rh/" + d.getId() + "/approuver")).andExpect(status().isOk())
                    .andExpect(jsonPath("$.statut").value("APPROUVEE"));
            assertThat(demandes.findById(d.getId()).orElseThrow().getStatut()).isEqualTo(StatutDemande.APPROUVEE);
        }

        @Test
        void neValidePasLaDemandeDUnEmploye() throws Exception {
            Demande d = demandeEnAttente(EMPLOYE); // validée par le manager, pas par les RH
            mvc.perform(post("/api/validations-rh/" + d.getId() + "/approuver")).andExpect(status().isForbidden());
        }

        @Test
        void leFiltreParEmployeResisteALInjectionSql() throws Exception {
            mvc.perform(get("/api/journal").param("employe", "' OR '1'='1")).andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(0)));
            mvc.perform(get("/api/journal").param("employe", "x'; DROP TABLE journal_action; --"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
            mvc.perform(get("/api/journal")).andExpect(status().isOk()); // la table existe toujours
        }

        @Test
        void uneActionInconnueEstRefusee() throws Exception {
            mvc.perform(get("/api/journal").param("action", "SUPPRESSION_TOTALE")).andExpect(status().isBadRequest());
        }
    }
}
