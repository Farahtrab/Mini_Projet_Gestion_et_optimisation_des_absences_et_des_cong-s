package tn.enetcom.gestionabsences;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.Employe;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;
import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;
import tn.enetcom.gestionabsences.repository.DemandeRepository;
import tn.enetcom.gestionabsences.repository.EmployeRepository;
import tn.enetcom.gestionabsences.service.DemandeService;

@ExtendWith(MockitoExtension.class)
class DemandeServiceTest {

    @Mock
    private DemandeRepository demandeRepository;

    @Mock
    private EmployeRepository employeRepository;

    @InjectMocks
    private DemandeService demandeService;

    private Employe employeTest;

    @BeforeEach
    void setUp() {
        employeTest = new Employe();
        employeTest.setId(1L);
        employeTest.setNom("Ben Salem");
        employeTest.setPrenom("Nadia");
        employeTest.setSoldeConge(BigDecimal.valueOf(10.00));
    }

    private Demande creerDemande(TypeAbsence type, Boolean justificatifFourni, String referenceJustificatif) {
        Demande d = new Demande();
        d.setReference("DEM-TEST");
        d.setEmploye(employeTest);
        d.setType(type);
        d.setDateDebut(LocalDate.now().plusDays(10));
        d.setDateFin(LocalDate.now().plusDays(13));
        d.setDuree(BigDecimal.valueOf(3));
        d.setJustificatifFourni(justificatifFourni);
        d.setReferenceJustificatif(referenceJustificatif);
        return d;
    }

    @Test
    @DisplayName("RG-02 : Doit refuser un congé payé si la date de début est dans moins de 7 jours")
    void testRG02_DelaiPrevenanceMoinsDe7Jours_DevraitEchouer() {
        when(employeRepository.findById(1L)).thenReturn(Optional.of(employeTest));

        Demande demande = new Demande();
        demande.setEmploye(employeTest);
        demande.setType(TypeAbsence.CONGE_PAYE);
        demande.setDateDebut(LocalDate.now().plusDays(2)); // Trop tôt (< 7 jours)
        demande.setDateFin(LocalDate.now().plusDays(5));
        demande.setDuree(BigDecimal.valueOf(3));

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> {
            demandeService.ajouterDemande(demande);
        });

        assertEquals("Le délai de prévenance pour un congé payé est de 7 jours minimum.", exception.getMessage());
    }

    @Test
    @DisplayName("RG-07 : Doit refuser un congé payé si la durée dépasse 15 jours ouvrés consécutifs")
    void testRG07_DureeSuperieureA15Jours_DevraitEchouer() {
        employeTest.setSoldeConge(BigDecimal.valueOf(25.00));
        when(employeRepository.findById(1L)).thenReturn(Optional.of(employeTest));

        Demande demande = new Demande();
        demande.setEmploye(employeTest);
        demande.setType(TypeAbsence.CONGE_PAYE);
        demande.setDateDebut(LocalDate.now().plusDays(10));
        demande.setDateFin(LocalDate.now().plusDays(32));
        demande.setDuree(BigDecimal.valueOf(16)); // > 15 jours !

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> {
            demandeService.ajouterDemande(demande);
        });

        assertEquals("La durée consécutive maximale pour un congé payé est de 15 jours ouvrés.",
                exception.getMessage());
    }

    @Test
    @DisplayName("RG-05 : Doit refuser un congé payé si le solde disponible est inférieur à la durée demandée")
    void testRG05_SoldeInsuffisant_DevraitEchouer() {
        employeTest.setSoldeConge(BigDecimal.valueOf(5.00));
        when(employeRepository.findById(1L)).thenReturn(Optional.of(employeTest));

        Demande demande = new Demande();
        demande.setEmploye(employeTest);
        demande.setType(TypeAbsence.CONGE_PAYE);
        demande.setDateDebut(LocalDate.now().plusDays(10));
        demande.setDuree(BigDecimal.valueOf(9.00)); // 9 demandés > 5 disponibles !

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> {
            demandeService.ajouterDemande(demande);
        });

        assertEquals("Solde insuffisant : vous disposez de 5.0 jours, durée demandée : 9.0 jours.",
                exception.getMessage());
    }

    @Test
    @DisplayName("RG-05 : L'approbation d'un congé payé doit passer le statut à APPROUVEE et décompter le solde")
    void testRG05_ApprouverDemande_DevraitDecompterSolde() {
        Demande demande = new Demande();
        demande.setId(10L);
        demande.setEmploye(employeTest); // Solde initial = 10
        demande.setType(TypeAbsence.CONGE_PAYE);
        demande.setDuree(BigDecimal.valueOf(4.00));
        demande.setStatut(StatutDemande.EN_ATTENTE);

        when(demandeRepository.findById(10L)).thenReturn(Optional.of(demande));
        when(demandeRepository.save(any(Demande.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Demande resultat = demandeService.approuverDemande(10L);

        assertEquals(StatutDemande.APPROUVEE, resultat.getStatut());
        assertNotNull(resultat.getDateDecision());
        assertEquals(BigDecimal.valueOf(6.00), employeTest.getSoldeConge());
        verify(employeRepository).save(employeTest);
        verify(demandeRepository).save(demande);
    }

    // =========================================================================
    // Tests des justificatifs obligatoires (RG-03) et annulation (RG-06)
    // =========================================================================

    @Test
    @DisplayName("Scénario 4 (Paul) : Maladie sans justificatif est refusée")
    void testPaul_MaladieSansJustificatif_DevraitEtreRefusee() {
        Demande demande = creerDemande(TypeAbsence.MALADIE, false, null);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> demandeService.ajouterDemande(demande));
        assertTrue(ex.getMessage().contains("justificatif est obligatoire"));
        verify(demandeRepository, never()).save(any());
    }

    @Test
    @DisplayName("Scénario 4 (Paul) : Maladie avec case cochée mais référence vide est refusée")
    void testPaul_MaladieCaseCocheeReferenceVide_DevraitEtreRefusee() {
        Demande demande = creerDemande(TypeAbsence.MALADIE, true, "   ");

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> demandeService.ajouterDemande(demande));
        assertTrue(ex.getMessage().contains("justificatif est obligatoire"));
        verify(demandeRepository, never()).save(any());
    }

    @Test
    @DisplayName("Scénario 4 (Paul) : Maladie avec justificatif et référence est acceptée")
    void testPaul_MaladieAvecJustificatif_DevraitEtreAcceptee() {
        Demande demande = creerDemande(TypeAbsence.MALADIE, true, "certificat médical");
        when(employeRepository.findById(1L)).thenReturn(Optional.of(employeTest));
        when(demandeRepository.save(demande)).thenReturn(demande);

        Demande resultat = demandeService.ajouterDemande(demande);

        assertNotNull(resultat);
        verify(demandeRepository, times(1)).save(demande);
    }

    @Test
    @DisplayName("Scénario 4 (Karim) : Congé naissance sans justificatif est refusé")
    void testKarim_NaissanceSansJustificatif_DevraitEtreRefusee() {
        Demande demande = creerDemande(TypeAbsence.CONGE_NAISSANCE, false, null);

        assertThrows(IllegalArgumentException.class, () -> demandeService.ajouterDemande(demande));
        verify(demandeRepository, never()).save(any());
    }

    @Test
    @DisplayName("Scénario 4 (Léa) : Congé décès avec justificatif est accepté")
    void testLea_DecesAvecJustificatif_DevraitEtreAcceptee() {
        Demande demande = creerDemande(TypeAbsence.CONGE_DECES, true, "acte de décès");
        when(employeRepository.findById(1L)).thenReturn(Optional.of(employeTest));
        when(demandeRepository.save(demande)).thenReturn(demande);

        Demande resultat = demandeService.ajouterDemande(demande);

        assertNotNull(resultat);
        verify(demandeRepository, times(1)).save(demande);
    }

    @Test
    @DisplayName("Scénario 2 (Karim) : Annuler une demande en attente ne retire rien du solde")
    void testKarim_AnnulerDemandeEnAttente_StatutDevientAnnuleeEtSoldeIntact() {
        Demande demande = creerDemande(TypeAbsence.CONGE_PAYE, false, null);
        demande.setId(10L);
        demande.setDuree(BigDecimal.valueOf(3));
        demande.setStatut(StatutDemande.EN_ATTENTE);

        when(demandeRepository.findById(10L)).thenReturn(Optional.of(demande));
        when(demandeRepository.save(demande)).thenReturn(demande);

        Demande resultat = demandeService.annulerDemande(10L);

        assertEquals(StatutDemande.ANNULEE, resultat.getStatut());
        assertEquals(BigDecimal.valueOf(10.0), employeTest.getSoldeConge());
        verify(demandeRepository, times(1)).save(demande);
    }

    @Test
    @DisplayName("Mes demandes : Récupérer toutes les demandes d'un employé")
    void testKarim_ConsulterSesDemandes_DevraitRenvoyerListe() {
        Long employeId = 1L;
        Demande d1 = creerDemande(TypeAbsence.CONGE_PAYE, false, null);
        Demande d2 = creerDemande(TypeAbsence.CONGE_NAISSANCE, true, "extrait-naissance");

        when(demandeRepository.findByEmployeId(employeId)).thenReturn(List.of(d1, d2));

        List<Demande> mesDemandes = demandeService.getDemandesByEmploye(employeId);

        assertEquals(2, mesDemandes.size());
        verify(demandeRepository, times(1)).findByEmployeId(employeId);
    }

    @Test
    @DisplayName("RG-08 : Doit refuser une demande qui chevauche une autre demande déjà active")
    void testRG08_ChevauchementDemandeExistante_DevraitEchouer() {
        when(employeRepository.findById(1L)).thenReturn(Optional.of(employeTest));

        // Demande déjà existante en base du 10 au 15
        Demande existante = new Demande();
        existante.setId(99L);
        existante.setEmploye(employeTest);
        existante.setDateDebut(LocalDate.now().plusDays(10));
        existante.setDateFin(LocalDate.now().plusDays(15));
        existante.setStatut(StatutDemande.APPROUVEE);

        when(demandeRepository.findByEmployeIdAndStatutIn(eq(1L), anyList()))
                .thenReturn(List.of(existante));

        // Nouvelle demande qui chevauche (du 12 au 18)
        Demande nouvelle = new Demande();
        nouvelle.setEmploye(employeTest);
        nouvelle.setType(TypeAbsence.CONGE_PAYE);
        nouvelle.setDateDebut(LocalDate.now().plusDays(12));
        nouvelle.setDateFin(LocalDate.now().plusDays(18));
        nouvelle.setDuree(BigDecimal.valueOf(5));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            demandeService.ajouterDemande(nouvelle);
        });

        assertTrue(ex.getMessage().contains("RG-08 : Période en chevauchement"));
    }

    @Test
    @DisplayName("RG-11 : Un manager ne peut pas approuver sa propre demande")
    void testRG11_AutoApprobationInterdite_DevraitEchouer() {
        Demande demande = new Demande();
        demande.setId(50L);
        demande.setEmploye(employeTest); // employeTest a l'ID 1L
        demande.setStatut(StatutDemande.EN_ATTENTE);

        when(demandeRepository.findById(50L)).thenReturn(Optional.of(demande));

        // Le validateur (1L) est le même que l'employé de la demande (1L)
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            demandeService.approuverDemande(50L, 1L);
        });

        assertTrue(ex.getMessage().contains("RG-11"));
    }
}
