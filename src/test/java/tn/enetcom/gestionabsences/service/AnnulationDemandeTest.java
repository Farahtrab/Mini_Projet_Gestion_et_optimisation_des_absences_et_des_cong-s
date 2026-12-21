package tn.enetcom.gestionabsences.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.Employe;
import tn.enetcom.gestionabsences.entity.Equipe;
import tn.enetcom.gestionabsences.entity.enums.RoleEmploye;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;
import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;
import tn.enetcom.gestionabsences.repository.DemandeRepository;
import tn.enetcom.gestionabsences.repository.EmployeRepository;

/** Scénario 7 : effet de l'annulation sur le solde (mail et journal : voir SuiviDemandeTest). */
class AnnulationDemandeTest {

    private final DemandeRepository demandes = mock(DemandeRepository.class);
    private final EmployeRepository employes = mock(EmployeRepository.class);
    private final DemandeService service = new DemandeService(demandes, employes);

    private final Equipe support = new Equipe();
    private Employe nadia;
    private Employe lea;
    private Demande demande;

    private Employe employe(long id, String prenom, RoleEmploye role) {
        Employe e = new Employe();
        e.setId(id);
        e.setPrenom(prenom);
        e.setNom("Test");
        e.setRole(role);
        e.setEquipe(support);
        e.setSoldeConge(new BigDecimal("6"));
        return e;
    }

    @BeforeEach
    void preparer() {
        support.setId(1L);
        nadia = employe(1L, "Nadia", RoleEmploye.MANAGER);
        lea = employe(2L, "Léa", RoleEmploye.EMPLOYE);
        Employe karim = employe(3L, "Karim", RoleEmploye.EMPLOYE);
        demande = new Demande();
        demande.setReference("DEM-2027-S2-1");
        demande.setEmploye(lea);
        demande.setType(TypeAbsence.CONGE_PAYE);
        demande.setDuree(new BigDecimal("4"));
        when(demandes.findById(10L)).thenReturn(Optional.of(demande));
        when(demandes.save(any())).thenAnswer(appel -> appel.getArgument(0));
        when(employes.findByEquipeIdAndActifTrue(1L)).thenReturn(List.of(nadia, lea, karim));
    }

    @Test
    void demandeApprouvee_soldeRetabli() {
        demande.setStatut(StatutDemande.APPROUVEE);

        service.annulerDemande(10L);

        assertEquals(StatutDemande.ANNULEE, demande.getStatut());
        assertEquals(0, new BigDecimal("10").compareTo(lea.getSoldeConge()));
    }

    @Test
    void demandeEnAttente_soldeInchange() {
        demande.setStatut(StatutDemande.EN_ATTENTE);

        service.annulerDemande(10L);

        assertEquals(0, new BigDecimal("6").compareTo(lea.getSoldeConge()));
    }

    @Test
    void demandeDejaAnnulee_refuseeEtSoldeInchange() {
        demande.setStatut(StatutDemande.ANNULEE);

        assertThrows(IllegalArgumentException.class, () -> service.annulerDemande(10L));
        assertEquals(0, new BigDecimal("6").compareTo(lea.getSoldeConge()));
    }
}
