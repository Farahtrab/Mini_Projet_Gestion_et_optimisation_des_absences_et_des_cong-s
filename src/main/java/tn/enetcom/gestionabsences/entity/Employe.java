package tn.enetcom.gestionabsences.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.List;
import tn.enetcom.gestionabsences.entity.enums.RoleEmploye;

@Entity
@Table(name = "employe")
@com.fasterxml.jackson.annotation.JsonIgnoreProperties({ "hibernateLazyInitializer", "handler" })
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

    @Column(name = "solde_conge", nullable = false, precision = 5, scale = 2)
    private BigDecimal soldeConge = BigDecimal.ZERO;

    @Column(nullable = false)
    private Boolean actif = true;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", length = 20)
    private RoleEmploye role = RoleEmploye.EMPLOYE;

    // Plusieurs employés peuvent appartenir à une équipe
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "equipe_id", nullable = false)
    private Equipe equipe;

    // Un employé peut déposer plusieurs demandes
    @com.fasterxml.jackson.annotation.JsonIgnore
    @OneToMany(mappedBy = "employe", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Demande> demandes = new ArrayList<>();

    public Employe() {
    }

    public Employe(String matricule, String nom, String prenom, String email, LocalDate dateEmbauche,
            BigDecimal soldeConge, Equipe equipe) {
        this(matricule, nom, prenom, email, dateEmbauche, soldeConge, equipe, RoleEmploye.EMPLOYE);
    }

    public Employe(String matricule, String nom, String prenom, String email, LocalDate dateEmbauche,
            BigDecimal soldeConge, Equipe equipe, RoleEmploye role) {
        this.matricule = matricule;
        this.nom = nom;
        this.prenom = prenom;
        this.email = email;
        this.dateEmbauche = dateEmbauche;
        this.soldeConge = soldeConge;
        this.equipe = equipe;
        this.actif = true;
        this.role = (role != null) ? role : RoleEmploye.EMPLOYE;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getMatricule() {
        return matricule;
    }

    public void setMatricule(String matricule) {
        this.matricule = matricule;
    }

    public String getNom() {
        return nom;
    }

    public void setNom(String nom) {
        this.nom = nom;
    }

    public String getPrenom() {
        return prenom;
    }

    public void setPrenom(String prenom) {
        this.prenom = prenom;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public LocalDate getDateEmbauche() {
        return dateEmbauche;
    }

    public void setDateEmbauche(LocalDate dateEmbauche) {
        this.dateEmbauche = dateEmbauche;
    }

    public BigDecimal getSoldeConge() {
        return soldeConge;
    }

    public void setSoldeConge(BigDecimal soldeConge) {
        this.soldeConge = soldeConge;
    }

    public Boolean getActif() {
        return actif;
    }

    public void setActif(Boolean actif) {
        this.actif = actif;
    }

    public Equipe getEquipe() {
        return equipe;
    }

    public void setEquipe(Equipe equipe) {
        this.equipe = equipe;
    }

    public List<Demande> getDemandes() {
        return demandes;
    }

    public void setDemandes(List<Demande> demandes) {
        this.demandes = demandes;
    }

    public RoleEmploye getRole() {
        return role;
    }

    public void setRole(RoleEmploye role) {
        this.role = role;
    }

    public boolean isManager() {
        return RoleEmploye.MANAGER.equals(this.role);
    }

    public boolean isRh() {
        return RoleEmploye.RH.equals(this.role);
    }

    /**
     * Calcule l'ancienneté en années à partir de la date d'embauche.
     */
    @Transient
    public Integer getAnciennete() {
        if (dateEmbauche == null) {
            return 0;
        }
        return Math.max(0, Period.between(dateEmbauche, LocalDate.now()).getYears());
    }

    @Transient
    @com.fasterxml.jackson.annotation.JsonIgnore
    public String getNomComplet() {
        return prenom + " " + nom;
    }

    /**
     * Définit l'ancienneté en déduisant la date d'embauche.
     */
    public void setAnciennete(Integer anciennete) {
        if (anciennete != null) {
            this.dateEmbauche = LocalDate.now().minusYears(anciennete);
        }
    }
}
