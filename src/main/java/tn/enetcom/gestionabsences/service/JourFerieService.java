package tn.enetcom.gestionabsences.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tn.enetcom.gestionabsences.dto.JourFerieDto;
import tn.enetcom.gestionabsences.dto.JourFerieRequest;
import tn.enetcom.gestionabsences.entity.JourFerie;
import tn.enetcom.gestionabsences.repository.JourFerieRepository;
import tn.enetcom.gestionabsences.service.exception.RegleMetierException;
import tn.enetcom.gestionabsences.service.exception.RessourceIntrouvableException;

@Service
@Transactional
public class JourFerieService {

    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final JourFerieRepository repository;

    public JourFerieService(JourFerieRepository repository) {
        this.repository = repository;
    }

    /** Tous les jours fériés, ou ceux d'une année si {@code annee} est renseignée. */
    @Transactional(readOnly = true)
    public List<JourFerieDto> lister(Integer annee) {
        List<JourFerie> liste = annee == null
                ? repository.findAllByOrderByDateAsc()
                : repository.findByDateBetweenOrderByDateAsc(LocalDate.of(annee, 1, 1), LocalDate.of(annee, 12, 31));
        return liste.stream().map(JourFerieDto::de).toList();
    }

    @Transactional(readOnly = true)
    public JourFerieDto trouver(Long id) {
        return JourFerieDto.de(charger(id));
    }

    public JourFerieDto creer(JourFerieRequest req) {
        verifierDateLibre(req.date(), null);
        JourFerie jour = new JourFerie(req.date(), req.libelle().trim());
        return JourFerieDto.de(repository.save(jour));
    }

    public JourFerieDto modifier(Long id, JourFerieRequest req) {
        JourFerie jour = charger(id);
        verifierDateLibre(req.date(), id);
        jour.setDate(req.date());
        jour.setLibelle(req.libelle().trim());
        return JourFerieDto.de(jour);
    }

    public void supprimer(Long id) {
        repository.delete(charger(id));
    }

    private JourFerie charger(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Jour férié introuvable (id " + id + ")."));
    }

    /** Pas deux jours fériés à la même date. */
    private void verifierDateLibre(LocalDate date, Long idCourant) {
        repository.findByDate(date)
                .filter(existant -> !existant.getId().equals(idCourant))
                .ifPresent(existant -> {
                    throw new RegleMetierException("Un jour férié existe déjà le " + date.format(FORMAT)
                            + " (« " + existant.getLibelle() + " »).");
                });
    }
}
