package tn.enetcom.gestionabsences;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.Employe;
import tn.enetcom.gestionabsences.entity.Equipe;
import tn.enetcom.gestionabsences.entity.enums.RoleEmploye;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;
import tn.enetcom.gestionabsences.repository.DemandeRepository;
import tn.enetcom.gestionabsences.repository.EmployeRepository;
import tn.enetcom.gestionabsences.service.JourOuvreService;
import tn.enetcom.gestionabsences.service.RegleValidationService;

@ExtendWith(MockitoExtension.class)
class ValidationServiceTest {

    @Mock
    private DemandeRepository demandeRepository;

    @Mock
    private EmployeRepository employeRepository;

    @Mock
    private JourOuvreService jourOuvreService;

    @InjectMocks
    private RegleValidationService validationService;

    private Equipe equipeSupport;
    private Employe sonia;
    private Employe karim;

    @BeforeEach
    void setUp() {
        equipeSupport = new Equipe();
        equipeSupport.setId(1L);
        equipeSupport.setNom("Support");
        equipeSupport.setEffectifMinimal(4);

        sonia = new Employe();
        sonia.setId(10L);
        sonia.setNom("Sonia");
        sonia.setEquipe(equipeSupport);

        karim = new Employe();
        karim.setId(20L);
        karim.setNom("Karim");
        karim.setEquipe(equipeSupport);
    }

    @Test
    @DisplayName("RG-09 - Scénario 3 : Sonia demande un congé alors que Karim est déjà absent, détecte 3 jours critiques")
    void testScenario3_SoniaEtKarim_DetecteJoursCritiques() {
        // Demande de Karim (déjà approuvée du 26/07 au 30/07/2027)
        Demande demandeKarim = new Demande();
        demandeKarim.setId(101L);
        demandeKarim.setEmploye(karim);
        demandeKarim.setStatut(StatutDemande.APPROUVEE);
        demandeKarim.setDateDebut(LocalDate.of(2027, 7, 26));
        demandeKarim.setDateFin(LocalDate.of(2027, 7, 30));

        // Demande de Sonia (du 28/07 au 02/08/2027)
        LocalDate debutSonia = LocalDate.of(2027, 7, 28);
        LocalDate finSonia = LocalDate.of(2027, 8, 2);
        Demande demandeSonia = new Demande();
        demandeSonia.setId(102L);
        demandeSonia.setEmploye(sonia);
        demandeSonia.setDateDebut(debutSonia);
        demandeSonia.setDateFin(finSonia);

        // Configuration des mocks :
        // Effectif total = 5
        when(employeRepository.countByEquipeIdAndActifTrue(1L)).thenReturn(5L);

        // Demandes approuvées de l'équipe sur la période : celle de Karim
        when(demandeRepository.findDemandesEquipeSurPeriode(1L, StatutDemande.APPROUVEE, debutSonia, finSonia))
                .thenReturn(List.of(demandeKarim));

        // Jours ouvrés de la période : 28, 29, 30 juillet et 2 août (31 juil et 1er
        // août étant weekend)
        LocalDate j28 = LocalDate.of(2027, 7, 28);
        LocalDate j29 = LocalDate.of(2027, 7, 29);
        LocalDate j30 = LocalDate.of(2027, 7, 30);
        LocalDate j02 = LocalDate.of(2027, 8, 2);
        when(jourOuvreService.getJoursOuvres(debutSonia, finSonia))
                .thenReturn(List.of(j28, j29, j30, j02));

        // Exécution
        List<LocalDate> joursCritiques = validationService.calculerJoursSousEffectif(demandeSonia);

        // Vérifications :
        // 28, 29 et 30 juillet sont critiques (effectif = 5 - 1(Karim) - 1(Sonia) = 3 <
        // 4)
        // 2 août n'est PAS critique (Karim est revenu, effectif = 5 - 0 - 1(Sonia) = 4
        // >= 4)
        assertEquals(3, joursCritiques.size());
        assertTrue(joursCritiques.contains(j28));
        assertTrue(joursCritiques.contains(j29));
        assertTrue(joursCritiques.contains(j30));
        assertFalse(joursCritiques.contains(j02));
    }

    @Test
    @DisplayName("RG-09 - Aucun collègue absent, l'effectif minimal reste garanti")
    void testCalculerJoursSousEffectif_AucunCollegueAbsent_DevraitRenvoyerListeVide() {
        LocalDate debut = LocalDate.of(2027, 7, 28);
        LocalDate fin = LocalDate.of(2027, 7, 30);
        Demande demandeSonia = new Demande();
        demandeSonia.setEmploye(sonia);
        demandeSonia.setDateDebut(debut);
        demandeSonia.setDateFin(fin);

        when(employeRepository.countByEquipeIdAndActifTrue(1L)).thenReturn(5L);
        when(demandeRepository.findDemandesEquipeSurPeriode(1L, StatutDemande.APPROUVEE, debut, fin))
                .thenReturn(new ArrayList<>());
        when(jourOuvreService.getJoursOuvres(debut, fin))
                .thenReturn(List.of(debut, debut.plusDays(1), fin));

        List<LocalDate> joursCritiques = validationService.calculerJoursSousEffectif(demandeSonia);

        // 5 - 0 - 1 = 4 >= 4 -> Pas de jour critique et -1 en éliminant sinda
        assertTrue(joursCritiques.isEmpty());
    }

    @Test
    @DisplayName("RG-09 - Demande invalide ou sans équipe retourne liste vide")
    void testCalculerJoursSousEffectif_DemandeInvalide_DevraitRenvoyerListeVide() {
        assertTrue(validationService.calculerJoursSousEffectif(null).isEmpty());

        Demande demandeSansDates = new Demande();
        demandeSansDates.setEmploye(sonia);
        assertTrue(validationService.calculerJoursSousEffectif(demandeSansDates).isEmpty());

        Demande demandeSansEquipe = new Demande();
        Employe employeSeul = new Employe();
        demandeSansEquipe.setEmploye(employeSeul);
        demandeSansEquipe.setDateDebut(LocalDate.now());
        demandeSansEquipe.setDateFin(LocalDate.now().plusDays(2));
        assertTrue(validationService.calculerJoursSousEffectif(demandeSansEquipe).isEmpty());
    }

    // ==========================================
    // Tests RG-10 : Validation par le supérieur direct & RG-11
    // ==========================================

    @Test
    @DisplayName("RG-10 - Nadia (Manager de Support) valide la demande de Sonia (Employé de Support) : Autorisé")
    void testValidationParManagerAttitre_DevraitEtreAutorisee() {
        Employe nadia = new Employe();
        nadia.setId(1L);
        nadia.setNom("Nadia");
        nadia.setRole(RoleEmploye.MANAGER);
        nadia.setEquipe(equipeSupport);

        Demande demandeSonia = new Demande();
        demandeSonia.setId(201L);
        demandeSonia.setEmploye(sonia);

        assertDoesNotThrow(() -> validationService.verifierDroitValidation(nadia, demandeSonia));
        assertTrue(validationService.peutValider(nadia, demandeSonia));
    }

    @Test
    @DisplayName("RG-11 - Nadia (Manager) tente de valider sa propre demande : Rejeté")
    void testAutoValidationParManager_DevraitEtreRejetee() {
        Employe nadia = new Employe();
        nadia.setId(1L);
        nadia.setNom("Nadia");
        nadia.setRole(RoleEmploye.MANAGER);
        nadia.setEquipe(equipeSupport);

        Demande demandeNadia = new Demande();
        demandeNadia.setId(202L);
        demandeNadia.setEmploye(nadia);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> validationService.verifierDroitValidation(nadia, demandeNadia));
        assertEquals("Un collaborateur ne peut pas valider sa propre demande d'absence.", ex.getMessage());
        assertFalse(validationService.peutValider(nadia, demandeNadia));
    }

    @Test
    @DisplayName("RG-11 - Omar (RH) valide la demande de Nadia (Manager) : Autorisé")
    void testValidationManagerParRH_DevraitEtreAutorisee() {
        Equipe equipeRh = new Equipe();
        equipeRh.setId(2L);
        equipeRh.setNom("Ressources Humaines");

        Employe omar = new Employe();
        omar.setId(6L);
        omar.setNom("Omar");
        omar.setRole(RoleEmploye.RH);
        omar.setEquipe(equipeRh);

        Employe nadia = new Employe();
        nadia.setId(1L);
        nadia.setNom("Nadia");
        nadia.setRole(RoleEmploye.MANAGER);
        nadia.setEquipe(equipeSupport);

        Demande demandeNadia = new Demande();
        demandeNadia.setId(203L);
        demandeNadia.setEmploye(nadia);

        assertDoesNotThrow(() -> validationService.verifierDroitValidation(omar, demandeNadia));
        assertTrue(validationService.peutValider(omar, demandeNadia));
    }

    @Test
    @DisplayName("RG-11 - Un autre manager tente de valider la demande d'un manager : Rejeté (seul RH)")
    void testValidationManagerParAutreManager_DevraitEtreRejetee() {
        Employe autreManager = new Employe();
        autreManager.setId(99L);
        autreManager.setRole(RoleEmploye.MANAGER);

        Employe nadia = new Employe();
        nadia.setId(1L);
        nadia.setRole(RoleEmploye.MANAGER);

        Demande demandeNadia = new Demande();
        demandeNadia.setEmploye(nadia);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> validationService.verifierDroitValidation(autreManager, demandeNadia));
        assertEquals("La demande d'un manager doit obligatoirement être validée par les Ressources Humaines.",
                ex.getMessage());
        assertFalse(validationService.peutValider(autreManager, demandeNadia));
    }

    @Test
    @DisplayName("RG-10 - Un manager d'une autre équipe tente de valider la demande de Sonia : Rejeté")
    void testValidationParManagerAutreEquipe_DevraitEtreRejetee() {
        Equipe equipeDev = new Equipe();
        equipeDev.setId(3L);
        equipeDev.setNom("Développement");

        Employe managerDev = new Employe();
        managerDev.setId(88L);
        managerDev.setRole(RoleEmploye.MANAGER);
        managerDev.setEquipe(equipeDev);

        Demande demandeSonia = new Demande();
        demandeSonia.setEmploye(sonia);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> validationService.verifierDroitValidation(managerDev, demandeSonia));
        assertEquals("Seul le manager attitré de l'équipe peut valider cette demande.", ex.getMessage());
        assertFalse(validationService.peutValider(managerDev, demandeSonia));
    }

    @Test
    @DisplayName("RG-10 - Un employé standard tente de valider la demande d'un collègue : Rejeté")
    void testValidationParSimpleEmploye_DevraitEtreRejetee() {
        karim.setRole(RoleEmploye.EMPLOYE);

        Demande demandeSonia = new Demande();
        demandeSonia.setEmploye(sonia);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> validationService.verifierDroitValidation(karim, demandeSonia));
        assertEquals("Un employé standard n'a pas les droits pour valider une demande.", ex.getMessage());
        assertFalse(validationService.peutValider(karim, demandeSonia));
    }

    @Test
    @DisplayName("RG-10 - Paramètres nuls lèvent une exception")
    void testValidationParametresInvalides_DevraitLeverException() {
        Demande demande = new Demande();
        demande.setEmploye(sonia);

        assertThrows(IllegalArgumentException.class, () -> validationService.verifierDroitValidation(null, demande));
        assertThrows(IllegalArgumentException.class, () -> validationService.verifierDroitValidation(sonia, null));
        assertThrows(IllegalArgumentException.class, () -> validationService.verifierDroitValidation(sonia, new Demande()));

    }

    @Test
    @DisplayName("RG-09 - Dates alternatives : trouve la période la plus proche après le retour du collègue")
    void testTrouverDatesAlternatives_PeriodeTrouvee() {
        Demande congeKarim = new Demande();
        congeKarim.setEmploye(karim);
        congeKarim.setStatut(StatutDemande.APPROUVEE);
        congeKarim.setDateDebut(LocalDate.of(2027, 7, 26));
        congeKarim.setDateFin(LocalDate.of(2027, 7, 30));

        Demande demandeSonia = new Demande();
        demandeSonia.setEmploye(sonia);
        demandeSonia.setDateDebut(LocalDate.of(2027, 7, 28));
        demandeSonia.setDateFin(LocalDate.of(2027, 7, 30));

        when(jourOuvreService.getJoursOuvres(any(LocalDate.class), any(LocalDate.class)))
                .thenAnswer(inv -> {
                    LocalDate start = inv.getArgument(0);
                    LocalDate end = inv.getArgument(1);
                    List<LocalDate> days = new ArrayList<>();
                    for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
                        if (d.getDayOfWeek().getValue() <= 5) {
                            days.add(d);
                        }
                    }
                    return days;
                });

        when(employeRepository.countByEquipeIdAndActifTrue(1L)).thenReturn(5L);
        when(demandeRepository.findDemandesEquipeSurPeriode(eq(1L), eq(StatutDemande.APPROUVEE), any(), any()))
                .thenReturn(List.of(congeKarim));

        var result = validationService.trouverDatesAlternatives(demandeSonia);

        assertTrue(result.isPresent());
        assertEquals(LocalDate.of(2027, 8, 2), result.get().get("dateDebut"));
        assertEquals(LocalDate.of(2027, 8, 4), result.get().get("dateFin"));
    }

    @Test
    @DisplayName("RG-09 - Dates alternatives : retourne vide si aucune période ne respecte le quorum")
    void testTrouverDatesAlternatives_AucunePeriodeDisponible() {
        Demande longCongeKarim = new Demande();
        longCongeKarim.setEmploye(karim);
        longCongeKarim.setStatut(StatutDemande.APPROUVEE);
        longCongeKarim.setDateDebut(LocalDate.of(2027, 7, 1));
        longCongeKarim.setDateFin(LocalDate.of(2027, 12, 31));

        Demande demandeSonia = new Demande();
        demandeSonia.setEmploye(sonia);
        demandeSonia.setDateDebut(LocalDate.of(2027, 7, 28));
        demandeSonia.setDateFin(LocalDate.of(2027, 7, 30));

        when(jourOuvreService.getJoursOuvres(any(LocalDate.class), any(LocalDate.class)))
                .thenAnswer(inv -> {
                    LocalDate start = inv.getArgument(0);
                    LocalDate end = inv.getArgument(1);
                    List<LocalDate> days = new ArrayList<>();
                    for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
                        if (d.getDayOfWeek().getValue() <= 5) {
                            days.add(d);
                        }
                    }
                    return days;
                });

        when(employeRepository.countByEquipeIdAndActifTrue(1L)).thenReturn(5L);
        when(demandeRepository.findDemandesEquipeSurPeriode(eq(1L), eq(StatutDemande.APPROUVEE), any(), any()))
                .thenReturn(List.of(longCongeKarim));

        var result = validationService.trouverDatesAlternatives(demandeSonia);

        assertTrue(result.isEmpty());
    }
}
