package tn.enetcom.gestionabsences;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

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
import tn.enetcom.gestionabsences.service.DemandeService;

// Tests unitaires du contrôle des justificatifs (Tâche M4 - Sprint 3, Scénario 4)
@ExtendWith(MockitoExtension.class)
class DemandeServiceTest {

    @Mock
    private DemandeRepository demandeRepository;

    @InjectMocks
    private DemandeService demandeService;

    private Demande creerDemande(TypeAbsence type, Boolean justificatifFourni, String referenceJustificatif) {
        Demande d = new Demande();
        d.setReference("DEM-TEST");
        d.setType(type);
        d.setDateDebut(LocalDate.of(2027, 7, 5));
        d.setDateFin(LocalDate.of(2027, 7, 7));
        d.setDuree(BigDecimal.valueOf(3));
        d.setJustificatifFourni(justificatifFourni);
        d.setReferenceJustificatif(referenceJustificatif);
        return d;
    }

    // 1. Scénario 4 (Paul) : Maladie sans justificatif -> Refusée
    @Test
    @DisplayName("Scénario 4 (Paul) : Maladie sans justificatif est refusée")
    void testPaul_MaladieSansJustificatif_DevraitEtreRefusee() {
        Demande demande = creerDemande(TypeAbsence.MALADIE, false, null);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> demandeService.ajouterDemande(demande));
        assertTrue(ex.getMessage().contains("justificatif est obligatoire"));
        verify(demandeRepository, never()).save(any());
    }

    // 2. Scénario 4 (Paul) : Maladie avec case cochée mais référence vide ->
    // Refusée
    @Test
    @DisplayName("Scénario 4 (Paul) : Maladie cochée mais référence vide est refusée")
    void testPaul_MaladieCaseCocheeReferenceVide_DevraitEtreRefusee() {
        Demande demande = creerDemande(TypeAbsence.MALADIE, true, "   ");

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> demandeService.ajouterDemande(demande));
        assertTrue(ex.getMessage().contains("justificatif est obligatoire"));
        verify(demandeRepository, never()).save(any());
    }

    // 3. Scénario 4 (Paul) : Maladie avec case cochée et référence -> Acceptée
    @Test
    @DisplayName("Scénario 4 (Paul) : Maladie avec justificatif et référence est acceptée")
    void testPaul_MaladieAvecJustificatif_DevraitEtreAcceptee() {
        Demande demande = creerDemande(TypeAbsence.MALADIE, true, "certificat médical");
        when(demandeRepository.save(demande)).thenReturn(demande);

        Demande resultat = demandeService.ajouterDemande(demande);

        assertNotNull(resultat);
        verify(demandeRepository, times(1)).save(demande);
    }

    // 4. Scénario 4 (Karim) : Naissance sans justificatif -> Refusée
    @Test
    @DisplayName("Scénario 4 (Karim) : Congé naissance sans justificatif est refusé")
    void testKarim_NaissanceSansJustificatif_DevraitEtreRefusee() {
        Demande demande = creerDemande(TypeAbsence.CONGE_NAISSANCE, false, null);

        assertThrows(IllegalArgumentException.class, () -> demandeService.ajouterDemande(demande));
        verify(demandeRepository, never()).save(any());
    }

    // 5. Scénario 4 (Léa) : Décès avec justificatif -> Acceptée
    @Test
    @DisplayName("Scénario 4 (Léa) : Congé décès avec justificatif est accepté")
    void testLea_DecesAvecJustificatif_DevraitEtreAcceptee() {
        Demande demande = creerDemande(TypeAbsence.CONGE_DECES, true, "acte de décès");
        when(demandeRepository.save(demande)).thenReturn(demande);

        Demande resultat = demandeService.ajouterDemande(demande);

        assertNotNull(resultat);
        verify(demandeRepository, times(1)).save(demande);
    }

    // 6. Congé payé : Aucun justificatif requis -> Acceptée
    @Test
    @DisplayName("Règle générale : Congé payé sans justificatif est accepté")
    void testCongePayeSansJustificatif_DevraitEtreAccepte() {
        Demande demande = creerDemande(TypeAbsence.CONGE_PAYE, false, null);
        when(demandeRepository.save(demande)).thenReturn(demande);

        Demande resultat = demandeService.ajouterDemande(demande);

        assertNotNull(resultat);
        verify(demandeRepository, times(1)).save(demande);
    }

    // 7. Congé sans solde : Aucun justificatif requis -> Acceptée
    @Test
    @DisplayName("Règle générale : Congé sans solde sans justificatif est accepté")
    void testCongeSansSoldeSansJustificatif_DevraitEtreAccepte() {
        Demande demande = creerDemande(TypeAbsence.CONGE_SANS_SOLDE, false, null);
        when(demandeRepository.save(demande)).thenReturn(demande);

        Demande resultat = demandeService.ajouterDemande(demande);

        assertNotNull(resultat);
        verify(demandeRepository, times(1)).save(demande);
    }

    // =========================================================================
    // Tests Écran "Mes demandes" & Annulation (Tâche M4 - Sprint 3, Scénario 2)
    // =========================================================================

    // 8. Scénario 2 (Karim) : Annuler une demande en attente -> Statut ANNULEE et
    // solde intact
    @Test
    @DisplayName("Scénario 2 (Karim) : Annuler une demande de 3j en attente ne retire rien du solde")
    void testKarim_AnnulerDemandeEnAttente_StatutDevientAnnuleeEtSoldeIntact() {
        Employe karim = new Employe();
        karim.setId(3L);
        karim.setNom("Ben Salah");
        karim.setPrenom("Karim");
        karim.setSoldeConge(BigDecimal.valueOf(20));

        Demande demande = creerDemande(TypeAbsence.CONGE_PAYE, false, null);
        demande.setId(10L);
        demande.setEmploye(karim);
        demande.setDuree(BigDecimal.valueOf(3));
        demande.setStatut(StatutDemande.EN_ATTENTE);

        when(demandeRepository.findById(10L)).thenReturn(Optional.of(demande));
        when(demandeRepository.save(demande)).thenReturn(demande);

        Demande resultat = demandeService.annulerDemande(10L);

        // Vérification 1 : La demande passe bien au statut ANNULEE
        assertEquals(StatutDemande.ANNULEE, resultat.getStatut());

        // Vérification 2 : Le solde de Karim reste intact (aucun jour retiré : 20j)
        assertEquals(BigDecimal.valueOf(20), karim.getSoldeConge());

        verify(demandeRepository, times(1)).save(demande);
    }

    // 9. Annulation impossible : Demande déjà annulée
    @Test
    @DisplayName("Annulation impossible : Demande déjà annulée lève une exception")
    void testAnnulerDemande_DejaAnnulee_DevraitLeverException() {
        Demande demande = creerDemande(TypeAbsence.CONGE_PAYE, false, null);
        demande.setId(11L);
        demande.setStatut(StatutDemande.ANNULEE);

        when(demandeRepository.findById(11L)).thenReturn(Optional.of(demande));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> demandeService.annulerDemande(11L));
        assertTrue(ex.getMessage().contains("déjà annulée"));
        verify(demandeRepository, never()).save(any());
    }

    // 10. Annulation impossible : Demande déjà refusée
    @Test
    @DisplayName("Annulation impossible : Demande refusée lève une exception")
    void testAnnulerDemande_Refusee_DevraitLeverException() {
        Demande demande = creerDemande(TypeAbsence.CONGE_PAYE, false, null);
        demande.setId(12L);
        demande.setStatut(StatutDemande.REFUSEE);

        when(demandeRepository.findById(12L)).thenReturn(Optional.of(demande));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> demandeService.annulerDemande(12L));
        assertTrue(ex.getMessage().contains("refusée ne peut pas être annulée"));
        verify(demandeRepository, never()).save(any());
    }

    // 11. Consulter les demandes d'un employé (Mes demandes)
    @Test
    @DisplayName("Mes demandes : Récupérer toutes les demandes d'un employé")
    void testKarim_ConsulterSesDemandes_DevraitRenvoyerListe() {
        Long employeId = 3L;
        Demande d1 = creerDemande(TypeAbsence.CONGE_PAYE, false, null);
        Demande d2 = creerDemande(TypeAbsence.CONGE_NAISSANCE, true, "extrait-naissance");

        when(demandeRepository.findByEmployeId(employeId)).thenReturn(List.of(d1, d2));

        List<Demande> mesDemandes = demandeService.getDemandesByEmploye(employeId);

        assertEquals(2, mesDemandes.size());
        verify(demandeRepository, times(1)).findByEmployeId(employeId);
    }
}
