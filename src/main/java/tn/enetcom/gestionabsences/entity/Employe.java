package tn.enetcom.gestionabsences.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Period;

import jakarta.persistence.*;
import tn.enetcom.gestionabsences.entity.enums.RoleEmploye;

/** Employé. Colonnes alignées sur le schéma commun du binôme B (table employe). */
@Entity
@Table(name = "employe")
public class Employe {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 30)
    private String matricule;

    @Column(nullable = false, length = 100)
    private String nom;

    @Column(nullable = false, length = 100)
    private String prenom;

    @Column(nullable = false, unique = true, length = 150)
    private String email;

    @Column(name = "date_embauche", nullable = false)
    private LocalDate dateEmbauche;

    /** Solde de congé payé, en jours (demi-journées possibles). */
    @Column(name = "solde_conge", nullable = false, precision = 5, scale = 2)
    private BigDecimal soldeConge = BigDecimal.ZERO;

    @Column(nullable = false)
    private Boolean actif = true;

    /** Rôle dans l'équipe : employé, manager (valide les demandes de son équipe) ou RH (même champ que le binôme B). */
    @Enumerated(EnumType.STRING)
    @Column(name = "role", length = 20)
    private RoleEmploye role = RoleEmploye.EMPLOYE;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "equipe_id", nullable = false)
    private Equipe equipe;

    public Employe() {
    }

    public Long getId() { return id; }

    public String getMatricule() { return matricule; }
    public void setMatricule(String matricule) { this.matricule = matricule; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getPrenom() { return prenom; }
    public void setPrenom(String prenom) { this.prenom = prenom; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public LocalDate getDateEmbauche() { return dateEmbauche; }
    public void setDateEmbauche(LocalDate dateEmbauche) { this.dateEmbauche = dateEmbauche; }

    public BigDecimal getSoldeConge() { return soldeConge; }
    public void setSoldeConge(BigDecimal soldeConge) { this.soldeConge = soldeConge; }

    public Boolean getActif() { return actif; }
    public void setActif(Boolean actif) { this.actif = actif; }

    public RoleEmploye getRole() { return role; }
    public void setRole(RoleEmploye role) { this.role = role; }

    public boolean isManager() { return RoleEmploye.MANAGER.equals(role); }
    public boolean isRh() { return RoleEmploye.RH.equals(role); }

    public Equipe getEquipe() { return equipe; }
    public void setEquipe(Equipe equipe) { this.equipe = equipe; }

    /**
     * Ancienneté en années complètes, calculée depuis la date d'embauche (même calcul que
     * les binômes B et C). Utilisée dans le score : 5 × rotation + min(ancienneté, 10).
     */
    @Transient
    public Integer getAnciennete() {
        if (dateEmbauche == null) {
            return 0;
        }
        return Math.max(0, Period.between(dateEmbauche, LocalDate.now()).getYears());
    }

    @Transient
    public String getNomComplet() { return prenom + " " + nom; }
}
