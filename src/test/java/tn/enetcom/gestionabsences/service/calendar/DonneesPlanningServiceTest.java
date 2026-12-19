package tn.enetcom.gestionabsences.service.calendar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import tn.enetcom.gestionabsences.dto.DonneesPlanningDto;
import tn.enetcom.gestionabsences.dto.DonneesPlanningDto.AbsencePlanning;
import tn.enetcom.gestionabsences.dto.DonneesPlanningDto.EmployePlanning;
import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.Employe;
import tn.enetcom.gestionabsences.entity.Equipe;
import tn.enetcom.gestionabsences.entity.enums.RoleEmploye;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;
import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;
import tn.enetcom.gestionabsences.repository.DemandeRepository;
import tn.enetcom.gestionabsences.repository.EmployeRepository;
import tn.enetcom.gestionabsences.repository.EquipeRepository;
import tn.enetcom.gestionabsences.repository.JourFerieRepository;

class DonneesPlanningServiceTest {

    private final EmployeRepository employes = mock(EmployeRepository.class);
    private final DemandeRepository demandes = mock(DemandeRepository.class);
    private final DonneesPlanningService service = new DonneesPlanningService(employes,
            mock(EquipeRepository.class), mock(JourFerieRepository.class), demandes);

    @BeforeEach
    void preparer() {
        Employe nadia = employe(1, "Nadia", 1, RoleEmploye.MANAGER);
        Employe lea = employe(2, "Léa", 1, null);
        Employe karim = employe(3, "Karim", 1, RoleEmploye.EMPLOYE);
        Employe omar = employe(6, "Omar", 2, RoleEmploye.RH);
        Employe sami = employe(7, "Sami", 2, RoleEmploye.MANAGER);
        when(employes.findAll()).thenReturn(List.of(nadia, lea, karim, omar, sami));
        List<Demande> liste = List.of(
                demande(10, lea, TypeAbsence.MALADIE, StatutDemande.APPROUVEE),
                demande(11, lea, TypeAbsence.CONGE_PAYE, StatutDemande.REFUSEE),
                demande(12, karim, TypeAbsence.CONGE_PAYE, StatutDemande.EN_ATTENTE));
        when(demandes.findAll()).thenReturn(liste);
    }

    @Test
    void unCollegueNeVoitNiLeMotifNiLesDemandesRefuseesNiLeSoldeRG04() {
        DonneesPlanningDto donnees = service.pour("Karim");

        assertEquals(3L, donnees.utilisateurId());
        assertEquals(Map.of(10L, "ABSENT", 12L, "CONGE_PAYE"), types(donnees));
        assertNull(solde(donnees, 2));
        assertEquals(BigDecimal.TEN, solde(donnees, 3));
    }

    @Test
    void lAuteurVoitToutesSesDemandes() {
        assertEquals(Map.of(10L, "MALADIE", 11L, "CONGE_PAYE", 12L, "CONGE_PAYE"), types(service.pour("léa")));
    }

    @Test
    void leMotifEstVisibleDuManagerDeLEquipeEtDesRhSeulement() {
        assertEquals("MALADIE", types(service.pour("Nadia")).get(10L));
        assertEquals("MALADIE", types(service.pour("Omar")).get(10L));
        assertEquals("ABSENT", types(service.pour("Sami")).get(10L));
    }

    @Test
    void unPrenomInconnuNeDesigneJamaisUnAutreEmploye() {
        assertThrows(IllegalArgumentException.class, () -> service.pour("Ines"));
    }

    private static Map<Long, String> types(DonneesPlanningDto donnees) {
        return donnees.absences().stream().collect(Collectors.toMap(AbsencePlanning::id, AbsencePlanning::type));
    }

    private static BigDecimal solde(DonneesPlanningDto donnees, long id) {
        return donnees.employes().stream().filter(e -> e.id() == id).findFirst().map(EmployePlanning::solde).orElse(null);
    }

    private static Employe employe(long id, String prenom, long equipeId, RoleEmploye role) {
        Equipe equipe = new Equipe();
        equipe.setId(equipeId);
        Employe employe = new Employe();
        employe.setId(id);
        employe.setPrenom(prenom);
        employe.setNom("Test");
        employe.setEquipe(equipe);
        employe.setRole(role);
        employe.setSoldeConge(BigDecimal.TEN);
        return employe;
    }

    private static Demande demande(long id, Employe employe, TypeAbsence type, StatutDemande statut) {
        Demande demande = new Demande();
        demande.setId(id);
        demande.setEmploye(employe);
        demande.setType(type);
        demande.setStatut(statut);
        demande.setDateDebut(LocalDate.of(2027, 8, 16));
        demande.setDateFin(LocalDate.of(2027, 8, 20));
        demande.setDuree(BigDecimal.valueOf(5));
        return demande;
    }
}
