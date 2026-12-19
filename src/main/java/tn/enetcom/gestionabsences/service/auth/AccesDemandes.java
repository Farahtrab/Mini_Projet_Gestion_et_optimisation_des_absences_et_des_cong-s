package tn.enetcom.gestionabsences.service.auth;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.Employe;
import tn.enetcom.gestionabsences.repository.EmployeRepository;
import tn.enetcom.gestionabsences.repository.ValidationRepository;

/**
 * Qui peut voir ou annuler une demande (M1), utilisé par SecurityConfig pour /api/demandes.
 * Une demande contient la référence du justificatif : un collègue ne doit jamais la lire.
 * Une demande ou un employé inconnu est refusé comme les autres.
 */
@Service
@Transactional(readOnly = true)
public class AccesDemandes {

    private final ValidationRepository demandes;
    private final EmployeRepository employes;

    public AccesDemandes(ValidationRepository demandes, EmployeRepository employes) {
        this.demandes = demandes;
        this.employes = employes;
    }

    /** Lire une demande : son auteur, le manager de son équipe, les RH. */
    public boolean peutLire(Authentication compte, String idDemande) {
        return demandes.findById(Long.valueOf(idDemande))
                .map(d -> estRh(compte) || estAuteur(compte, d) || estManagerDe(compte, d.getEmploye()))
                .orElse(false);
    }

    /** Annuler une demande : seulement son auteur. */
    public boolean peutAnnuler(Authentication compte, String idDemande) {
        return demandes.findById(Long.valueOf(idDemande)).map(d -> estAuteur(compte, d)).orElse(false);
    }

    /** Lire toutes les demandes d'un employé : lui-même, le manager de son équipe, les RH. */
    public boolean peutLireEmploye(Authentication compte, String idEmploye) {
        return employes.findById(Long.valueOf(idEmploye))
                .map(e -> estRh(compte) || e.getEmail().equalsIgnoreCase(compte.getName()) || estManagerDe(compte, e))
                .orElse(false);
    }

    private static boolean estAuteur(Authentication compte, Demande demande) {
        return demande.getEmploye().getEmail().equalsIgnoreCase(compte.getName());
    }

    private boolean estManagerDe(Authentication compte, Employe employe) {
        return aLeRole(compte, "ROLE_MANAGER") && employes.findByEmailIgnoreCase(compte.getName())
                .map(m -> m.getEquipe().getId().equals(employe.getEquipe().getId()))
                .orElse(false);
    }

    private static boolean estRh(Authentication compte) {
        return aLeRole(compte, "ROLE_RH");
    }

    private static boolean aLeRole(Authentication compte, String role) {
        return compte.getAuthorities().stream().anyMatch(a -> role.equals(a.getAuthority()));
    }
}
