package tn.enetcom.gestionabsences.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tn.enetcom.gestionabsences.entity.Employe;
import tn.enetcom.gestionabsences.entity.Equipe;
import tn.enetcom.gestionabsences.repository.EmployeRepository;
import tn.enetcom.gestionabsences.repository.EquipeRepository;

@Service
@Transactional
public class EmployeService {

    private final EmployeRepository employeRepository;
    private final EquipeRepository equipeRepository;

    public EmployeService(
            EmployeRepository employeRepository,
            EquipeRepository equipeRepository) {

        this.employeRepository = employeRepository;
        this.equipeRepository = equipeRepository;
    }

    @Transactional(readOnly = true)
    public List<Employe> getAllEmployes() {
        return employeRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Employe getEmployeById(Long id) {

        return employeRepository.findById(id)
                .orElseThrow(() ->
                    new IllegalArgumentException(
                        "Employe introuvable avec ID : " + id
                    )
                );
    }

    public Employe ajouterEmploye(Employe employe) {

        if (employe.getEquipe() == null ||
                employe.getEquipe().getId() == null) {
            throw new IllegalArgumentException(
                    "Une equipe doit etre associee a l'employe"
            );
        }

        Long equipeId = employe.getEquipe().getId();

        Equipe equipe = equipeRepository.findById(equipeId)
                .orElseThrow(() ->
                    new IllegalArgumentException(
                        "Equipe introuvable avec ID : " + equipeId
                    )
                );

        employe.setEquipe(equipe);

        return employeRepository.save(employe);
    }

    public Employe modifierEmploye(Long id, Employe nouvellesDonnees) {

        Employe employe = getEmployeById(id);

        employe.setNom(nouvellesDonnees.getNom());
        employe.setPrenom(nouvellesDonnees.getPrenom());
        employe.setEmail(nouvellesDonnees.getEmail());
        employe.setAnciennete(nouvellesDonnees.getAnciennete());
        employe.setSoldeConge(nouvellesDonnees.getSoldeConge());

        if (nouvellesDonnees.getEquipe() != null &&
                nouvellesDonnees.getEquipe().getId() != null) {

            Long equipeId = nouvellesDonnees.getEquipe().getId();

            Equipe equipe = equipeRepository.findById(equipeId)
                    .orElseThrow(() ->
                        new IllegalArgumentException(
                            "Equipe introuvable avec ID : " + equipeId
                        )
                    );

            employe.setEquipe(equipe);
        }

        return employeRepository.save(employe);
    }

    public void supprimerEmploye(Long id) {

        Employe employe = getEmployeById(id);

        employeRepository.delete(employe);
    }
}