package tn.enetcom.gestionabsences.securite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;
import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;
import tn.enetcom.gestionabsences.repository.EmployeRepository;
import tn.enetcom.gestionabsences.repository.ValidationRepository;

/** Points où le code des trois binômes se rencontre. Base du scénario 1 ; tout est annulé à la fin. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class FusionBinomesTest {

    static final RequestPostProcessor RH = user("omar.rh@entreprise.tn").roles("RH");
    static final RequestPostProcessor NADIA = user("nadia.manager@entreprise.tn").roles("MANAGER");
    static final RequestPostProcessor LEA = user("lea.martin@entreprise.tn").roles("EMPLOYE");

    @Autowired MockMvc mvc;
    @Autowired EmployeRepository employes;
    @Autowired ValidationRepository demandes;

    Demande demande(String email, TypeAbsence type, String debut, String fin, int duree, StatutDemande statut) {
        var d = new Demande("TEST-FUSION-" + System.nanoTime() % 1_000_000,
                employes.findByEmailIgnoreCase(email).orElseThrow(), type, LocalDate.parse(debut),
                LocalDate.parse(fin), BigDecimal.valueOf(duree), type == TypeAbsence.MALADIE,
                type == TypeAbsence.MALADIE ? "CERTIF-FUSION" : null, null);
        d.setStatut(statut);
        return demandes.saveAndFlush(d);
    }

    @Test
    @DisplayName("Les adresses courtes (binôme C) suivent les mêmes rôles que les pages (binôme A)")
    void adressesCourtes() throws Exception {
        for (String url : new String[] {"/employees", "/teams", "/holidays", "/logs", "/optimize", "/approvals", "/stats"}) {
            mvc.perform(get(url).with(LEA)).andExpect(redirectedUrl("/acces-refuse.html"));
            mvc.perform(get(url).accept(MediaType.TEXT_HTML)).andExpect(redirectedUrl("/login.html"));
        }
        mvc.perform(get("/optimize").with(NADIA)).andExpect(status().isOk());
        mvc.perform(get("/logs").with(NADIA)).andExpect(redirectedUrl("/acces-refuse.html"));
        mvc.perform(get("/logs").with(RH)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Scénario 3 : sous l'effectif minimal, l'approbation demande une confirmation (RG-09)")
    void confirmationDuSousEffectif() throws Exception {
        demande("karim.trabelsi@entreprise.tn", TypeAbsence.CONGE_PAYE, "2027-07-26", "2027-07-30", 5, StatutDemande.APPROUVEE);
        Demande sonia = demande("sonia.dridi@entreprise.tn", TypeAbsence.CONGE_PAYE, "2027-07-28", "2027-08-02", 4,
                StatutDemande.EN_ATTENTE);
        String url = "/api/validations/" + sonia.getId() + "/approuver";

        mvc.perform(post(url).with(NADIA)).andExpect(status().isConflict())
                .andExpect(content().string(containsString("28 juillet 2027, 29 juillet 2027, 30 juillet 2027")))
                .andExpect(content().string(not(containsString("2 août 2027"))));
        assertThat(sonia.getStatut()).isEqualTo(StatutDemande.EN_ATTENTE);

        mvc.perform(post(url).param("confirmer", "true").with(NADIA)).andExpect(status().isOk());
        assertThat(sonia.getStatut()).isEqualTo(StatutDemande.APPROUVEE);
    }

    @Test
    @DisplayName("RG-04 : une collègue voit « Absent », même en demandant la vue manager")
    void motifConfidentiel() throws Exception {
        demande("paul.dubois@entreprise.tn", TypeAbsence.MALADIE, "2027-07-05", "2027-07-07", 3, StatutDemande.APPROUVEE);
        for (String url : new String[] {"/api/calendar/events?role=MANAGER", "/api/calendar/events?role=RH", "/api/donnees-ecran"}) {
            mvc.perform(get(url).with(LEA)).andExpect(status().isOk())
                    .andExpect(content().string(not(containsString("aladie"))))
                    .andExpect(content().string(not(containsString("MALADIE"))))
                    .andExpect(content().string(not(containsString("CERTIF-FUSION"))));
        }
        mvc.perform(get("/api/calendar/events").with(NADIA)).andExpect(content().string(containsString("Maladie")));
        mvc.perform(get("/api/donnees-ecran").with(NADIA)).andExpect(content().string(containsString("CERTIF-FUSION")));
    }

    @Test
    @DisplayName("RG-11 : un manager ne s'accorde pas son propre congé en validant un plan d'optimisation")
    void planSansSaPropreDemande() throws Exception {
        Demande nadia = demande("nadia.manager@entreprise.tn", TypeAbsence.CONGE_PAYE, "2027-09-20", "2027-09-20", 1,
                StatutDemande.EN_ATTENTE);
        mvc.perform(post("/api/optimisation/valider").with(NADIA).contentType(MediaType.APPLICATION_JSON)
                .content("{\"demandesAccordeesIds\":[" + nadia.getId() + "],\"demandesRefuseesIds\":[]}"))
                .andExpect(status().isForbidden());
        assertThat(nadia.getStatut()).isEqualTo(StatutDemande.EN_ATTENTE);
    }

    @Test
    @DisplayName("Statistiques : un manager ne voit que son équipe, les RH toutes")
    void statistiquesParRole() throws Exception {
        mvc.perform(get("/api/statistiques/tableau?mois=2027-07&teamId=2").with(NADIA)).andExpect(status().isOk())
                .andExpect(content().string(containsString("\"effectif\":5")));
        mvc.perform(get("/api/statistiques/tableau?mois=2027-07").with(RH))
                .andExpect(content().string(containsString("\"effectif\":6")));
        mvc.perform(get("/api/statistiques?mois=2027-07").with(NADIA)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Saisie d'un congé déjà accordé : réservée aux RH")
    void saisieHistorique() throws Exception {
        Long karim = employes.findByEmailIgnoreCase("karim.trabelsi@entreprise.tn").orElseThrow().getId();
        String corps = "{\"employe\":{\"id\":" + karim + "},\"type\":\"CONGE_PAYE\",\"dateDebut\":\"2025-08-11\",\"dateFin\":\"2025-08-15\"}";
        mvc.perform(post("/api/demandes?historique=true").with(LEA).contentType(MediaType.APPLICATION_JSON).content(corps))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/demandes?historique=true").with(RH).contentType(MediaType.APPLICATION_JSON).content(corps))
                .andExpect(status().isCreated()).andExpect(content().string(containsString("APPROUVEE")));
    }
}
