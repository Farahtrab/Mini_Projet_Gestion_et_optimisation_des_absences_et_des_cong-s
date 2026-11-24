package tn.enetcom.gestionabsences.controller;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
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
import tn.enetcom.gestionabsences.service.DemandeService;
import tn.enetcom.gestionabsences.service.JourOuvreService;

@RestController
@RequestMapping("/api/demandes")
@CrossOrigin(origins = "*")
public class DemandeController {

    private final DemandeService demandeService;
    private final JourOuvreService jourOuvreService;

    // Injection des deux services nécessaires via le constructeur
    public DemandeController(DemandeService demandeService, JourOuvreService jourOuvreService) {
        this.demandeService = demandeService;
        this.jourOuvreService = jourOuvreService;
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
        try {
            // Si la référence n'est pas fournie, on en génère une unique (ex: DEM-XXXXXX)
            if (demande.getReference() == null || demande.getReference().trim().isEmpty()) {
                demande.setReference("DEM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
            }

            // Calcul automatique de la durée en jours ouvrés si non renseignée
            if (demande.getDuree() == null && demande.getDateDebut() != null && demande.getDateFin() != null) {
                int dureeCalculee = jourOuvreService.calculerJoursOuvres(demande.getDateDebut(), demande.getDateFin());
                demande.setDuree(BigDecimal.valueOf(dureeCalculee));
            }

            Demande nouvelleDemande = demandeService.ajouterDemande(demande);
            return ResponseEntity.status(HttpStatus.CREATED).body(nouvelleDemande);

        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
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
            Demande demandeAnnulee = demandeService.annulerDemande(id);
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
    public ResponseEntity<?> approuverDemande(@PathVariable Long id) {
        try {
            Demande demandeApprouvee = demandeService.approuverDemande(id);
            return ResponseEntity.ok(demandeApprouvee);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Erreur lors de l'approbation : " + e.getMessage());
        }
    }
}
