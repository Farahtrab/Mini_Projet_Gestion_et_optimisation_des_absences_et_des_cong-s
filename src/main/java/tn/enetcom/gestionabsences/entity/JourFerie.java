package tn.enetcom.gestionabsences.entity;

import java.time.LocalDate;

import jakarta.persistence.*;

/** Jour férié saisi par les RH (les fêtes religieuses sont ressaisies chaque année). */
@Entity
@Table(name = "jour_ferie")
public class JourFerie {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "date", nullable = false, unique = true)
    private LocalDate date;

    @Column(nullable = false, length = 100)
    private String libelle;

    public JourFerie() {
    }

    public JourFerie(LocalDate date, String libelle) {
        this.date = date;
        this.libelle = libelle;
    }

    public Long getId() { return id; }

    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }

    public String getLibelle() { return libelle; }
    public void setLibelle(String libelle) { this.libelle = libelle; }
}
