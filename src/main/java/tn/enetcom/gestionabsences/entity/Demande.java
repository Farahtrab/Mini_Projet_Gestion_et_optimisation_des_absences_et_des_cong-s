package tn.enetcom.gestionabsences.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;
import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;

@Entity
@Table(name = "demande")
public class Demande {

    // Clé primaire auto-incrémentée
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Référence unique de la demande
    @Column(nullable = false, unique = true, length = 30)
    private String reference;

    // Employé concerné
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "employe_id", nullable = false)
    private Employe employe;

    // Type d'absence
    @Enumerated(EnumType.STRING)
    @Column(name = "type_absence", nullable = false, length = 30)
    private TypeAbsence type;

    // Date de début
    @Column(name = "date_debut", nullable = false)
    private LocalDate dateDebut;

    // Date de fin
    @Column(name = "date_fin", nullable = false)
    private LocalDate dateFin;

    // Durée en jours ouvrés
    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal duree;

    // Statut (EN_ATTENTE par défaut)
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutDemande statut = StatutDemande.EN_ATTENTE;

    // Case à cocher justificatif
    @Column(name = "justificatif_fourni", nullable = false)
    private Boolean justificatifFourni = false;

    // Référence du justificatif (confidentiel)
    @Column(name = "reference_justificatif")
    private String referenceJustificatif;

    // Motif libre
    @Column(columnDefinition = "TEXT")
    private String motif;

    // Date de création
    @Column(name = "date_creation", nullable = false)
    private LocalDateTime dateCreation = LocalDateTime.now();

    // Date de décision (manager / RH)
    @Column(name = "date_decision")
    private LocalDateTime dateDecision;

    // Commentaire du valideur
    @Column(name = "commentaire_decision", columnDefinition = "TEXT")
    private String commentaireDecision;

    public Demande() {
        this.statut = StatutDemande.EN_ATTENTE;
        this.justificatifFourni = false;
        this.dateCreation = LocalDateTime.now();
    }

    public Demande(String reference, Employe employe, TypeAbsence type, LocalDate dateDebut,
            LocalDate dateFin, BigDecimal duree, Boolean justificatifFourni,
            String referenceJustificatif, String motif) {
        this.reference = reference;
        this.employe = employe;
        this.type = type;
        this.dateDebut = dateDebut;
        this.dateFin = dateFin;
        this.duree = duree;
        this.justificatifFourni = (justificatifFourni != null) ? justificatifFourni : false;
        this.referenceJustificatif = referenceJustificatif;
        this.motif = motif;
        this.statut = StatutDemande.EN_ATTENTE;
        this.dateCreation = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getReference() {
        return reference;
    }

    public void setReference(String reference) {
        this.reference = reference;
    }

    public Employe getEmploye() {
        return employe;
    }

    public void setEmploye(Employe employe) {
        this.employe = employe;
    }

    public TypeAbsence getType() {
        return type;
    }

    public void setType(TypeAbsence type) {
        this.type = type;
    }

    public LocalDate getDateDebut() {
        return dateDebut;
    }

    public void setDateDebut(LocalDate dateDebut) {
        this.dateDebut = dateDebut;
    }

    public LocalDate getDateFin() {
        return dateFin;
    }

    public void setDateFin(LocalDate dateFin) {
        this.dateFin = dateFin;
    }

    public BigDecimal getDuree() {
        return duree;
    }

    public void setDuree(BigDecimal duree) {
        this.duree = duree;
    }

    public StatutDemande getStatut() {
        return statut;
    }

    public void setStatut(StatutDemande statut) {
        this.statut = statut;
    }

    public Boolean getJustificatifFourni() {
        return justificatifFourni;
    }

    public void setJustificatifFourni(Boolean justificatifFourni) {
        this.justificatifFourni = justificatifFourni;
    }

    public String getReferenceJustificatif() {
        return referenceJustificatif;
    }

    public void setReferenceJustificatif(String referenceJustificatif) {
        this.referenceJustificatif = referenceJustificatif;
    }

    public String getMotif() {
        return motif;
    }

    public void setMotif(String motif) {
        this.motif = motif;
    }

    public LocalDateTime getDateCreation() {
        return dateCreation;
    }

    public void setDateCreation(LocalDateTime dateCreation) {
        this.dateCreation = dateCreation;
    }

    public LocalDateTime getDateDecision() {
        return dateDecision;
    }

    public void setDateDecision(LocalDateTime dateDecision) {
        this.dateDecision = dateDecision;
    }

    public String getCommentaireDecision() {
        return commentaireDecision;
    }

    public void setCommentaireDecision(String commentaireDecision) {
        this.commentaireDecision = commentaireDecision;
    }
}
