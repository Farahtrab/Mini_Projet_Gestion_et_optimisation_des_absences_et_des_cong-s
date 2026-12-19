package tn.enetcom.gestionabsences.service.calendar;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;

import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.Employe;
import tn.enetcom.gestionabsences.entity.JourFerie;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;
import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;
import tn.enetcom.gestionabsences.repository.DemandeRepository;
import tn.enetcom.gestionabsences.repository.EquipeRepository;
import tn.enetcom.gestionabsences.repository.JourFerieRepository;

/** CalendarService alimenté par des dépôts simulés : l'équipe 1 a des absences, les autres n'en ont pas. */
public final class CalendrierDeTest {

    private CalendrierDeTest() {
    }

    public static CalendarService service() {
        JourFerie ferie = new JourFerie();
        ferie.setId(2L);
        ferie.setDate(LocalDate.of(2027, 8, 13));
        ferie.setLibelle("Fête de la Femme");
        JourFerieRepository feries = mock(JourFerieRepository.class);
        when(feries.findAll()).thenReturn(List.of(ferie));

        List<Demande> demandes = List.of(
                demande(1L, "Sonia", TypeAbsence.CONGE_PAYE, StatutDemande.APPROUVEE, 16, 20),
                demande(2L, "Paul", TypeAbsence.MALADIE, StatutDemande.APPROUVEE, 23, 23),
                demande(3L, "Karim", TypeAbsence.CONGE_PAYE, StatutDemande.EN_ATTENTE, 24, 24),
                demande(4L, "Léa", TypeAbsence.CONGE_DECES, StatutDemande.EN_ATTENTE, 25, 25));
        DemandeRepository depot = mock(DemandeRepository.class);
        when(depot.findAvecEmployeByStatutIn(any())).thenReturn(demandes);
        when(depot.findAvecEmployeByEquipeIdAndStatutIn(eq(1L), any())).thenReturn(demandes);

        return new CalendarService(depot, feries, mock(EquipeRepository.class));
    }

    private static Demande demande(Long id, String prenom, TypeAbsence type, StatutDemande statut, int du, int au) {
        Employe employe = new Employe();
        employe.setPrenom(prenom);
        employe.setNom("Test");
        Demande demande = new Demande();
        demande.setId(id);
        demande.setEmploye(employe);
        demande.setType(type);
        demande.setStatut(statut);
        demande.setDateDebut(LocalDate.of(2027, 8, du));
        demande.setDateFin(LocalDate.of(2027, 8, au));
        return demande;
    }
}
