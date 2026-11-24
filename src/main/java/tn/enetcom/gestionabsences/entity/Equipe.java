package tn.enetcom.gestionabsences.entity;

import jakarta.persistence.*;
import java.util.List;

@Entity
@Table(name = "equipe")
@com.fasterxml.jackson.annotation.JsonIgnoreProperties({ "hibernateLazyInitializer", "handler" })
public class Equipe {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, unique = true)
	private String nom;

	@Column(name = "effectif_minimal", nullable = false)
	private Integer effectifMinimal;

	@com.fasterxml.jackson.annotation.JsonIgnore
	@OneToMany(mappedBy = "equipe")
	private List<Employe> employes;

	public Equipe() {
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public String getNom() {
		return nom;
	}

	public void setNom(String nom) {
		this.nom = nom;
	}

	public Integer getEffectifMinimal() {
		return effectifMinimal;
	}

	public void setEffectifMinimal(Integer effectifMinimal) {
		this.effectifMinimal = effectifMinimal;
	}

	public List<Employe> getEmployes() {
		return employes;
	}

	public void setEmployes(List<Employe> employes) {
		this.employes = employes;
	}

}
