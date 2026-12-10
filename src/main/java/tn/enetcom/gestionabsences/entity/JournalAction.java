package tn.enetcom.gestionabsences.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "journal_action")
public class JournalAction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "date_action", nullable = false)
    private LocalDateTime dateAction;

    @Column(nullable = false, length = 100)
    private String acteur;

    @Column(nullable = false, length = 50)
    private String action;

    @Column(name = "demande_reference", length = 30)
    private String demandeReference;

    @Column(columnDefinition = "TEXT")
    private String details;

    public JournalAction() {
    }

    public JournalAction(LocalDateTime dateAction, String acteur, String action, String demandeReference, String details) {
        this.dateAction = dateAction;
        this.acteur = acteur;
        this.action = action;
        this.demandeReference = demandeReference;
        this.details = details;
    }

    public Long getId() {
        return id;
    }

    public LocalDateTime getDateAction() {
        return dateAction;
    }

    public void setDateAction(LocalDateTime dateAction) {
        this.dateAction = dateAction;
    }

    public String getActeur() {
        return acteur;
    }

    public void setActeur(String acteur) {
        this.acteur = acteur;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getDemandeReference() {
        return demandeReference;
    }

    public void setDemandeReference(String demandeReference) {
        this.demandeReference = demandeReference;
    }

    public String getDetails() {
        return details;
    }

    public void setDetails(String details) {
        this.details = details;
    }
}
