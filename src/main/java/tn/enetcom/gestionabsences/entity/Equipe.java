package tn.enetcom.gestionabsences.entity;

import jakarta.persistence.*;

/** Équipe : l'effectif minimal est le nombre de présents à garantir chaque jour ouvré. */
@Entity
@Table(name = "equipe")
public class Equipe {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String nom;

    @Column(name = "effectif_minimal", nullable = false)
    private Integer effectifMinimal;

    public Equipe() {
    }

    public Long getId() { return id; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public Integer getEffectifMinimal() { return effectifMinimal; }
    public void setEffectifMinimal(Integer effectifMinimal) { this.effectifMinimal = effectifMinimal; }
}
