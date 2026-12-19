package tn.enetcom.gestionabsences;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import tn.enetcom.gestionabsences.controller.DemandeController;
import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;
import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;
import tn.enetcom.gestionabsences.service.DemandeService;
import tn.enetcom.gestionabsences.service.JourOuvreService;

// Tests du contrôleur REST DemandeController (Tâche M4 - Étape 3)
@ExtendWith(MockitoExtension.class)
class DemandeControllerTest {

        private MockMvc mockMvc;

        @Mock
        private DemandeService demandeService;

        @Mock
        private JourOuvreService jourOuvreService;

        @Mock
        private tn.enetcom.gestionabsences.service.RegleValidationService validationService;

        @InjectMocks
        private DemandeController demandeController;

        @BeforeEach
        void setUp() {
                mockMvc = MockMvcBuilders.standaloneSetup(demandeController).build();
        }

        // 1. Test : Erreur métier (justificatif manquant) -> Statut 400 Bad Request
        @Test
        @DisplayName("API POST /api/demandes : justificatif manquant renvoie 400 Bad Request avec message d'erreur")
        void testCreerDemande_JustificatifManquant_DevraitRetourner400BadRequest() throws Exception {
                String messageErreur = "Un justificatif est obligatoire pour ce type d'absence (case cochée et référence renseignée).";

                when(demandeService.ajouterDemande(any(Demande.class)))
                                .thenThrow(new IllegalArgumentException(messageErreur));

                String jsonDemande = """
                                {
                                    "type": "MALADIE",
                                    "dateDebut": "2027-07-05",
                                    "dateFin": "2027-07-07",
                                    "justificatifFourni": false
                                }
                                """;

                mockMvc.perform(post("/api/demandes")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(jsonDemande))
                                .andExpect(status().isBadRequest())
                                .andExpect(content().string(messageErreur));
        }

        // 2. Test : Demande valide avec justificatif -> Statut 201 Created
        @Test
        @DisplayName("API POST /api/demandes : demande valide avec justificatif renvoie 201 Created")
        void testCreerDemande_Valide_DevraitRetourner201Created() throws Exception {
                Demande demandeEnregistree = new Demande();
                demandeEnregistree.setId(1L);
                demandeEnregistree.setReference("DEM-001");
                demandeEnregistree.setType(TypeAbsence.MALADIE);
                demandeEnregistree.setDuree(BigDecimal.valueOf(3));

                when(demandeService.ajouterDemande(any(Demande.class)))
                                .thenReturn(demandeEnregistree);

                String jsonDemande = """
                                {
                                    "type": "MALADIE",
                                    "dateDebut": "2027-07-05",
                                    "dateFin": "2027-07-07",
                                    "justificatifFourni": true,
                                    "referenceJustificatif": "certificat médical Dr. Trabelsi"
                                }
                                """;

                mockMvc.perform(post("/api/demandes")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(jsonDemande))
                                .andExpect(status().isCreated());
        }

        // 3. Test : Calcul automatique de la durée via API GET -> Statut 200 OK
        @Test
        @DisplayName("API GET /api/demandes/calculer-duree : renvoie le nombre de jours ouvrés calculé")
        void testCalculerDuree_DevraitRetournerNombreJours() throws Exception {
                LocalDate debut = LocalDate.of(2027, 8, 9);
                LocalDate fin = LocalDate.of(2027, 8, 13);

                when(jourOuvreService.calculerJoursOuvres(debut, fin)).thenReturn(4);

                mockMvc.perform(get("/api/demandes/calculer-duree")
                                .param("debut", "2027-08-09")
                                .param("fin", "2027-08-13"))
                                .andExpect(status().isOk())
                                .andExpect(content().string("4"));
        }

        // 4. Test : Consulter les demandes d'un employé -> Statut 200 OK
        @Test
        @DisplayName("API GET /api/demandes/employe/{id} : renvoie la liste des demandes de l'employé")
        void testGetDemandesParEmploye_DevraitRetournerListeDemandes() throws Exception {
                Demande d = new Demande();
                d.setId(10L);
                d.setReference("DEM-KARIM");
                d.setType(TypeAbsence.CONGE_PAYE);
                d.setDuree(BigDecimal.valueOf(3));
                d.setStatut(StatutDemande.EN_ATTENTE);

                when(demandeService.getDemandesByEmploye(3L)).thenReturn(List.of(d));

                mockMvc.perform(get("/api/demandes/employe/3"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$[0].reference").value("DEM-KARIM"))
                                .andExpect(jsonPath("$[0].duree").value(3))
                                .andExpect(jsonPath("$[0].statut").value("EN_ATTENTE"));
        }

        // 5. Test : Annuler une demande avec succès -> Statut 200 OK
        @Test
        @DisplayName("API PATCH /api/demandes/{id}/annuler : annulation réussie renvoie 200 OK")
        void testAnnulerDemande_Succes_DevraitRetourner200OK() throws Exception {
                Demande demandeAnnulee = new Demande();
                demandeAnnulee.setId(10L);
                demandeAnnulee.setStatut(StatutDemande.ANNULEE);

                when(demandeService.annulerDemande(10L)).thenReturn(demandeAnnulee);

                mockMvc.perform(patch("/api/demandes/10/annuler"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.statut").value("ANNULEE"));
        }

        // 6. Test : Annuler une demande impossible (déjà annulée) -> Statut 400 Bad
        // Request
        @Test
        @DisplayName("API PATCH /api/demandes/{id}/annuler : erreur d'annulation renvoie 400 Bad Request")
        void testAnnulerDemande_Erreur_DevraitRetourner400BadRequest() throws Exception {
                when(demandeService.annulerDemande(10L))
                                .thenThrow(new IllegalArgumentException("La demande est déjà annulée."));

                mockMvc.perform(patch("/api/demandes/10/annuler"))
                                .andExpect(status().isBadRequest())
                                .andExpect(content().string("La demande est déjà annulée."));
        }

        // 7. Test : Approuver une demande par le manager avec succès -> 200 OK
        @Test
        @DisplayName("API PUT /api/demandes/{id}/approuver : approbation par le supérieur direct")
        void testApprouverDemande_Succes() throws Exception {
                Demande d = new Demande();
                d.setId(10L);
                d.setStatut(StatutDemande.APPROUVEE);

                when(demandeService.approuverDemande(10L, 1L)).thenReturn(d);

                mockMvc.perform(put("/api/demandes/10/approuver?validateurId=1"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.statut").value("APPROUVEE"));
        }

        // 8. Test : Refuser une demande par le manager avec motif -> 200 OK
        @Test
        @DisplayName("API PUT /api/demandes/{id}/refuser : refus avec motif par le supérieur direct")
        void testRefuserDemande_Succes() throws Exception {
                Demande d = new Demande();
                d.setId(10L);
                d.setStatut(StatutDemande.REFUSEE);
                d.setCommentaireDecision("Sous-effectif");

                when(demandeService.refuserDemande(10L, 1L, "Sous-effectif")).thenReturn(d);

                mockMvc.perform(put("/api/demandes/10/refuser?validateurId=1")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"commentaire\":\"Sous-effectif\"}"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.statut").value("REFUSEE"))
                                .andExpect(jsonPath("$.commentaireDecision").value("Sous-effectif"));
        }

        // 9. Test : Calculer les jours critiques / effectif minimal -> 200 OK
        @Test
        @DisplayName("API GET /api/demandes/{id}/jours-critiques : renvoie la liste des jours sous-effectif")
        void testGetJoursCritiques() throws Exception {
                Demande d = new Demande();
                d.setId(10L);
                when(demandeService.getDemandeById(10L)).thenReturn(d);
                when(validationService.calculerJoursSousEffectif(d))
                                .thenReturn(List.of(LocalDate.of(2027, 7, 28)));

                mockMvc.perform(get("/api/demandes/10/jours-critiques"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$[0]").value("2027-07-28"));
        }
}
