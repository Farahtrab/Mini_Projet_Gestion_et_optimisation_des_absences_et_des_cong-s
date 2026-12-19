package tn.enetcom.gestionabsences.controller;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;
import tn.enetcom.gestionabsences.service.DemandeService;
import tn.enetcom.gestionabsences.service.JourOuvreService;
import tn.enetcom.gestionabsences.service.RegleValidationService;
import tn.enetcom.gestionabsences.service.SuiviDemandeService;
import tn.enetcom.gestionabsences.service.exception.AccesInterditException;

@RestController
@RequestMapping("/api/demandes")
@CrossOrigin(origins = "*")
public class DemandeController {

    private final DemandeService demandeService;
    private final JourOuvreService jourOuvreService;
    private final RegleValidationService validationService;
    private final SuiviDemandeService suivi;

    public DemandeController(DemandeService demandeService, JourOuvreService jourOuvreService) {
        this(demandeService, jourOuvreService, null);
    }

    public DemandeController(DemandeService demandeService, JourOuvreService jourOuvreService,
            RegleValidationService validationService) {
        this(demandeService, jourOuvreService, validationService, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public DemandeController(DemandeService demandeService, JourOuvreService jourOuvreService,
            RegleValidationService validationService, SuiviDemandeService suivi) {
        this.demandeService = demandeService;
        this.jourOuvreService = jourOuvreService;
        this.validationService = validationService;
        this.suivi = suivi;
    }

    // Endpoint : Calculer automatiquement les jours ouvrés entre deux dates
    // Appelé en direct par le JavaScript quand l'employé sélectionne ses dates
    @GetMapping("/calculer-duree")
    public ResponseEntity<Integer> calculerDuree(
            // @RequestParam : extrait les dates de l'URL
            @RequestParam("debut") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate debut,
            @RequestParam("fin") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin) {

        int nbJours = jourOuvreService.calculerJoursOuvres(debut, fin);
        return ResponseEntity.ok(nbJours);
    }

    // Endpoint : Consulter toutes les demandes
    @GetMapping
    public ResponseEntity<List<Demande>> listerDemandes() {
        List<Demande> demandes = demandeService.getAllDemandes();
        return ResponseEntity.ok(demandes);
    }

    // Endpoint : Consulter une demande spécifique par son ID
    @GetMapping("/{id}")
    public ResponseEntity<Demande> getDemandeParId(@PathVariable Long id) {
        Demande demande = demandeService.getDemandeById(id);
        return ResponseEntity.ok(demande);
    }

    // Endpoint : Enregistrer une nouvelle demande d'absence
    @PostMapping
    public ResponseEntity<?> creerDemande(@RequestBody Demande demande) {
        return creerDemande(demande, false);
    }

    // historique=true : congé déjà accordé dans le passé, saisi par les RH (scénario 1, étape 3)
    @PostMapping(params = "historique")
    public ResponseEntity<?> creerDemande(@RequestBody Demande demande,
            @RequestParam("historique") boolean historique) {
        try {
            // Binôme A : le demandeur est le compte connecté, la demande est toujours nouvelle et en attente
            if (suivi != null) {
                suivi.avantCreation(demande);
            }

            // Si la référence n'est pas fournie, on en génère une unique (ex: DEM-XXXXXX)
            if (demande.getReference() == null || demande.getReference().trim().isEmpty()) {
                demande.setReference("DEM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
            }

            // Calcul automatique de la durée en jours ouvrés si non renseignée
            if (demande.getDuree() == null && demande.getDateDebut() != null && demande.getDateFin() != null) {
                int dureeCalculee = jourOuvreService.calculerJoursOuvres(demande.getDateDebut(), demande.getDateFin());
                demande.setDuree(BigDecimal.valueOf(dureeCalculee));
            }

            if (historique && suivi != null) {
                suivi.verifierSaisieHistorique();
                Demande enregistree = demandeService.enregistrerHistorique(demande);
                suivi.apresSaisieHistorique(enregistree);
                return ResponseEntity.status(HttpStatus.CREATED).body(enregistree);
            }

            Demande nouvelleDemande = demandeService.ajouterDemande(demande);
            if (suivi != null) {
                suivi.apresCreation(nouvelleDemande); // mail au valideur + journal
            }
            return ResponseEntity.status(HttpStatus.CREATED).body(nouvelleDemande);

        } catch (IllegalArgumentException e) {
            if (suivi != null) {
                suivi.refusALaSaisie(demande, e.getMessage()); // conflit gardé au journal
            }
            return ResponseEntity.badRequest().body(e.getMessage());
        } catch (AccesInterditException e) {
            throw e; // 403 (GestionErreursController)
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Erreur lors de l'enregistrement de la demande : " + e.getMessage());
        }
    }

    // Endpoint : Consulter les demandes d'un employé (Écran "Mes demandes")
    @GetMapping("/employe/{employeId}")
    public ResponseEntity<List<Demande>> getDemandesParEmploye(@PathVariable Long employeId) {
        List<Demande> demandes = demandeService.getDemandesByEmploye(employeId);
        return ResponseEntity.ok(demandes);
    }

    // Endpoint : Annuler une demande (Scénario 2 : Karim annule sa demande)
    @PatchMapping("/{id}/annuler")
    public ResponseEntity<?> annulerDemande(@PathVariable Long id) {
        try {
            StatutDemande ancienStatut = suivi != null ? demandeService.getDemandeById(id).getStatut() : null;
            Demande demandeAnnulee = demandeService.annulerDemande(id);
            if (suivi != null) {
                suivi.apresAnnulation(demandeAnnulee, ancienStatut); // mail au valideur + journal
            }
            return ResponseEntity.ok(demandeAnnulee);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Erreur lors de l'annulation : " + e.getMessage());
        }
    }

    // Endpoint : Approuver une demande et décompter le solde (Manager / RH)
    @PutMapping("/{id}/approuver")
    public ResponseEntity<?> approuverDemande(
            @PathVariable Long id,
            @RequestParam(value = "validateurId", required = false) Long validateurId) {
        try {
            Demande demandeApprouvee = demandeService.approuverDemande(id, validateurId);
            return ResponseEntity.ok(demandeApprouvee);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Erreur lors de l'approbation : " + e.getMessage());
        }
    }

    // Endpoint : Refuser une demande avec motif (Manager / RH)
    @PutMapping("/{id}/refuser")
    public ResponseEntity<?> refuserDemande(
            @PathVariable Long id,
            @RequestParam(value = "validateurId", required = false) Long validateurId,
            @RequestBody(required = false) Map<String, String> body) {
        try {
            String motif = body != null ? body.get("commentaire") : null;
            if (motif == null && body != null) {
                motif = body.get("motif");
            }
            Demande demandeRefusee = demandeService.refuserDemande(id, validateurId, motif);
            return ResponseEntity.ok(demandeRefusee);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Erreur lors du refus : " + e.getMessage());
        }
    }

    // Endpoint : Vérifier l'effectif minimal / quorum pour une demande (RG-09)
    @GetMapping("/{id}/jours-critiques")
    public ResponseEntity<List<LocalDate>> getJoursCritiques(@PathVariable Long id) {
        Demande demande = demandeService.getDemandeById(id);
        if (validationService != null) {
            List<LocalDate> joursCritiques = validationService.calculerJoursSousEffectif(demande);
            return ResponseEntity.ok(joursCritiques);
        }
        return ResponseEntity.ok(List.of());
    }

    // Endpoint : Proposer la période alternative la plus proche respectant le
    // quorum (RG-09)
    @GetMapping("/{id}/dates-alternatives")
    public ResponseEntity<Map<String, Object>> getDatesAlternatives(@PathVariable Long id) {
        Demande demande = demandeService.getDemandeById(id);
        if (demande == null) {
            return ResponseEntity.notFound().build();
        }
        if (validationService == null) {
            return ResponseEntity.ok(Map.of("disponible", false, "message", "Service de validation indisponible."));
        }
        return validationService.trouverDatesAlternatives(demande)
                .<ResponseEntity<Map<String, Object>>>map(dates -> ResponseEntity.ok(Map.of("disponible", true,
                        "dateDebut", dates.get("dateDebut"), "dateFin", dates.get("dateFin"))))
                .orElseGet(() -> ResponseEntity
                        .ok(Map.of("disponible", false, "message", "Aucune période alternative disponible.")));
    }
}
