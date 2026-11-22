package tn.enetcom.gestionabsences.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tn.enetcom.gestionabsences.entity.JourFerie;
import tn.enetcom.gestionabsences.repository.JourFerieRepository;

@Service
@Transactional
public class JourFerieService {

    private final JourFerieRepository jourFerieRepository;

    public JourFerieService(
            JourFerieRepository jourFerieRepository) {
        this.jourFerieRepository = jourFerieRepository;
    }

    @Transactional(readOnly = true)
    public List<JourFerie> getAllJoursFeries() {
        return jourFerieRepository.findAll();
    }

    @Transactional(readOnly = true)
    public JourFerie getJourFerieById(Long id) {
        return jourFerieRepository.findById(id)
                .orElseThrow(() ->
                    new IllegalArgumentException(
                        "Jour ferie introuvable : " + id
                    )
                );
    }

    public JourFerie ajouterJourFerie(JourFerie jourFerie) {
        return jourFerieRepository.save(jourFerie);
    }

    public JourFerie modifierJourFerie(
            Long id, JourFerie nouvellesDonnees) {

        JourFerie jourFerie = getJourFerieById(id);

        jourFerie.setDate(nouvellesDonnees.getDate());
        jourFerie.setLibelle(nouvellesDonnees.getLibelle());

        return jourFerieRepository.save(jourFerie);
    }

    public void supprimerJourFerie(Long id) {

        JourFerie jourFerie = getJourFerieById(id);

        jourFerieRepository.delete(jourFerie);
    }
}