package tn.enetcom.gestionabsences.securite;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;
import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;
import tn.enetcom.gestionabsences.repository.EmployeRepository;
import tn.enetcom.gestionabsences.repository.ValidationRepository;

/** Cloche (M1, sprint 6) : chacun reçoit ses notifications, et seulement les siennes. Base locale, tout est annulé à la fin. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class NotificationEcranTest {

    static final String RH = "omar.rh@entreprise.tn";
    static final String MANAGER = "nadia.manager@entreprise.tn";
    static final String EMPLOYE = "lea.martin@entreprise.tn";
    static final String COLLEGUE = "karim.trabelsi@entreprise.tn";

    static final String A_VALIDER = "$[?(@.nature == 'A_VALIDER')].demandeId";
    static final String DECISIONS = "$[?(@.nature == 'DECISION')].demandeId";

    @Autowired MockMvc mvc;
    @Autowired EmployeRepository employes;
    @Autowired ValidationRepository demandes;

    Demande demande(String email) {
        var employe = employes.findByEmailIgnoreCase(email).orElseThrow();
        return demandes.saveAndFlush(new Demande("TEST-CLOCHE-" + System.nanoTime() % 1_000_000, employe,
                TypeAbsence.CONGE_PAYE, LocalDate.of(2027, 9, 20), LocalDate.of(2027, 9, 20), BigDecimal.ONE,
                false, null, null));
    }

    void decider(Demande d, StatutDemande statut, LocalDateTime date, String motif) {
        d.setStatut(statut);
        d.setDateDecision(date);
        d.setCommentaireDecision(motif);
        demandes.saveAndFlush(d);
    }

    ResultActions cloche(String email, String role) throws Exception {
        return mvc.perform(get("/api/notifications").with(user(email).roles(role))).andExpect(status().isOk());
    }

    static Integer id(Demande d) {
        return d.getId().intValue();
    }

    @Test
    @DisplayName("Sans connexion : 401")
    void sansConnexion() throws Exception {
        mvc.perform(get("/api/notifications")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Une demande d'employé arrive : son manager est prévenu, pas les RH ni un collègue")
    void nouvelleDemandeDUnEmploye() throws Exception {
        Demande d = demande(EMPLOYE);
        cloche(MANAGER, "MANAGER").andExpect(jsonPath(A_VALIDER, hasItem(id(d))));
        cloche(RH, "RH").andExpect(jsonPath(A_VALIDER, not(hasItem(id(d)))));
        cloche(COLLEGUE, "EMPLOYE").andExpect(jsonPath("$[*].demandeId", not(hasItem(id(d)))));
        cloche(EMPLOYE, "EMPLOYE").andExpect(jsonPath("$[*].demandeId", not(hasItem(id(d)))));
    }

    @Test
    @DisplayName("Une demande du manager arrive : les RH sont prévenus, pas le manager")
    void nouvelleDemandeDuManager() throws Exception {
        Demande d = demande(MANAGER);
        cloche(RH, "RH").andExpect(jsonPath(A_VALIDER, hasItem(id(d))));
        cloche(MANAGER, "MANAGER").andExpect(jsonPath(A_VALIDER, not(hasItem(id(d)))));
    }

    @Test
    @DisplayName("La décision est prise : l'employé est prévenu avec le motif, le manager n'a plus rien à traiter")
    void decisionPrise() throws Exception {
        Demande d = demande(EMPLOYE);
        decider(d, StatutDemande.REFUSEE, LocalDateTime.now(), "Effectif minimal");
        cloche(EMPLOYE, "EMPLOYE")
                .andExpect(jsonPath(DECISIONS, hasItem(id(d))))
                .andExpect(jsonPath("$[?(@.demandeId == " + d.getId() + ")].motif", hasItem("Effectif minimal")));
        cloche(MANAGER, "MANAGER").andExpect(jsonPath(A_VALIDER, not(hasItem(id(d)))));
        cloche(COLLEGUE, "EMPLOYE").andExpect(jsonPath("$[*].demandeId", not(hasItem(id(d)))));
    }

    @Test
    @DisplayName("Une décision de plus de 30 jours ou une demande annulée n'est plus affichée")
    void anciennesNotifications() throws Exception {
        Demande ancienne = demande(EMPLOYE);
        decider(ancienne, StatutDemande.APPROUVEE, LocalDateTime.now().minusDays(31), null);
        Demande annulee = demande(EMPLOYE);
        decider(annulee, StatutDemande.ANNULEE, LocalDateTime.now(), null);
        cloche(EMPLOYE, "EMPLOYE").andExpect(jsonPath("$[*].demandeId", not(hasItem(id(ancienne)))))
                .andExpect(jsonPath("$[*].demandeId", not(hasItem(id(annulee)))));
    }
}
