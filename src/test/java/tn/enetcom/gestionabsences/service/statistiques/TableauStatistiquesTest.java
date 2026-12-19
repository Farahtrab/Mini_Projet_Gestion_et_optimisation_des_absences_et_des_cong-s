package tn.enetcom.gestionabsences.service.statistiques;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import tn.enetcom.gestionabsences.dto.TableauStatistiquesDto;
import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.Employe;
import tn.enetcom.gestionabsences.entity.Equipe;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;
import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;
import tn.enetcom.gestionabsences.repository.DemandeRepository;
import tn.enetcom.gestionabsences.repository.EmployeRepository;
import tn.enetcom.gestionabsences.repository.EquipeRepository;
import tn.enetcom.gestionabsences.repository.JourFerieRepository;
import tn.enetcom.gestionabsences.service.JourOuvreService;

class TableauStatistiquesTest {

    private static final YearMonth JUILLET = YearMonth.of(2027, 7);

    private final DemandeRepository demandes = mock(DemandeRepository.class);
    private final EmployeRepository employes = mock(EmployeRepository.class);
    private final EquipeRepository equipes = mock(EquipeRepository.class);
    private final StatistiquesService service = new StatistiquesService(
            new JourOuvreService(mock(JourFerieRepository.class)), demandes, employes, equipes);

    private Demande demande(TypeAbsence type, StatutDemande statut, LocalDate debut, LocalDate fin) {
        Demande d = new Demande();
        d.setType(type);
        d.setStatut(statut);
        d.setDateDebut(debut);
        d.setDateFin(fin);
        return d;
    }

    @BeforeEach
    void scenario6() {
        Equipe support = new Equipe();
        support.setId(1L);
        support.setNom("Support");
        Equipe rh = new Equipe();
        rh.setId(2L);
        rh.setNom("RH");
        when(equipes.findAll()).thenReturn(List.of(support, rh));
        when(equipes.findById(1L)).thenReturn(Optional.of(support));

        Employe karim = new Employe();
        karim.setPrenom("Karim");
        karim.setNom("Trabelsi");
        karim.setEquipe(support);
        karim.setDateEmbauche(LocalDate.of(2021, 1, 15));
        karim.setSoldeConge(new BigDecimal("15.00"));
        when(employes.findByEquipeIdAndActifTrue(1L)).thenReturn(Collections.nCopies(5, karim));
        when(employes.findByEquipeIdAndActifTrue(2L)).thenReturn(List.of(karim));

        List<Demande> approuvees = List.of(
                demande(TypeAbsence.CONGE_PAYE, StatutDemande.APPROUVEE, LocalDate.of(2027, 7, 26), LocalDate.of(2027, 7, 30)),
                demande(TypeAbsence.CONGE_PAYE, StatutDemande.APPROUVEE, LocalDate.of(2027, 7, 28), LocalDate.of(2027, 8, 2)),
                demande(TypeAbsence.MALADIE, StatutDemande.APPROUVEE, LocalDate.of(2027, 7, 5), LocalDate.of(2027, 7, 7)));
        when(demandes.findByEquipeIdAndStatutAndPeriode(eq(1L), eq(StatutDemande.APPROUVEE),
                eq(JUILLET.atDay(1)), eq(JUILLET.atEndOfMonth()))).thenReturn(approuvees);
        when(demandes.findAvecEmployeByEquipeIdAndStatutIn(eq(1L), any())).thenReturn(List.of(
                approuvees.get(0), approuvees.get(1), approuvees.get(2),
                demande(TypeAbsence.CONGE_PAYE, StatutDemande.REFUSEE, LocalDate.of(2027, 8, 16), LocalDate.of(2027, 8, 20))));
    }

    @Test
    void scenario6_tableauDeLEquipeSupport() {
        TableauStatistiquesDto t = service.tableau(1L, JUILLET);

        assertEquals(5, t.effectif());
        assertEquals(11, t.statistiques().totalJoursAbsence());
        assertEquals(10.0, t.statistiques().tauxAbsenteisme(), 0.001);
        assertEquals(new TableauStatistiquesDto.Decisions(2, 1), t.decisionsParType().get(TypeAbsence.CONGE_PAYE));
        assertEquals(new TableauStatistiquesDto.Decisions(1, 0), t.decisionsParType().get(TypeAbsence.MALADIE));
        assertEquals(new TableauStatistiquesDto.SoldeEmploye("Karim Trabelsi", "Support", 6, new BigDecimal("15.00")),
                t.soldes().get(0));
    }

    @Test
    void evolutionSurSixMoisTermineeParLeMoisDemande() {
        List<TableauStatistiquesDto.PointEvolution> evolution = service.tableau(1L, JUILLET).evolution();
        assertEquals(6, evolution.size());
        assertEquals("2027-02", evolution.get(0).mois());
        assertEquals(new TableauStatistiquesDto.PointEvolution("2027-07", 10.0), evolution.get(5));
    }

    @Test
    void sansEquipeToutesLesEquipesSontCumulees() {
        TableauStatistiquesDto t = service.tableau(null, JUILLET);
        assertEquals(6, t.effectif());
        assertEquals(11, t.statistiques().totalJoursAbsence());
        assertEquals(List.of(new TableauStatistiquesDto.JoursEquipe("Support", 11),
                new TableauStatistiquesDto.JoursEquipe("RH", 0)), t.joursParEquipe());
    }

    @Test
    void equipeInconnueRenvoie404() {
        assertEquals(404, assertThrows(ResponseStatusException.class, () -> service.tableau(99L, JUILLET))
                .getStatusCode().value());
    }
}
