package tn.enetcom.gestionabsences.entity;

import java.time.LocalDateTime;

import jakarta.persistence.*;
import tn.enetcom.gestionabsences.entity.enums.TypeAction;

@Entity
@Table(name = "journal_action")
public class JournalAction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "date_action", nullable = false)
    private LocalDateTime dateAction;

    /** E-mail de l'auteur de l'action (null si c'est le système). */
    @Column(name = "auteur_email")
    private String auteurEmail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private TypeAction action;

    /** E-mail de l'employé concerné (sert au filtre par employé). */
    @Column(name = "employe_email")
    private String employeEmail;

    /** Numéro de la demande concernée, s'il y en a une. */
    @Column(name = "demande_id")
    private Long demandeId;

    @Column(length = 500)
    private String detail;

    public Long getId() { return id; }
    public LocalDateTime getDateAction() { return dateAction; }
    public void setDateAction(LocalDateTime dateAction) { this.dateAction = dateAction; }
    public String getAuteurEmail() { return auteurEmail; }
    public void setAuteurEmail(String auteurEmail) { this.auteurEmail = auteurEmail; }
    public TypeAction getAction() { return action; }
    public void setAction(TypeAction action) { this.action = action; }
    public String getEmployeEmail() { return employeEmail; }
    public void setEmployeEmail(String employeEmail) { this.employeEmail = employeEmail; }
    public Long getDemandeId() { return demandeId; }
    public void setDemandeId(Long demandeId) { this.demandeId = demandeId; }
    public String getDetail() { return detail; }
    public void setDetail(String detail) { this.detail = detail; }
}
