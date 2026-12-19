package tn.enetcom.gestionabsences.service.calendar;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tn.enetcom.gestionabsences.dto.CalendarEventDto;
import tn.enetcom.gestionabsences.dto.EquipeOptionDto;
import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.Employe;
import tn.enetcom.gestionabsences.entity.JourFerie;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;
import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;
import tn.enetcom.gestionabsences.repository.DemandeRepository;
import tn.enetcom.gestionabsences.repository.EquipeRepository;
import tn.enetcom.gestionabsences.repository.JourFerieRepository;

@Service
@Transactional(readOnly = true)
public class CalendarService {

    // Color codes matching our Figma design system
    public static final String COLOR_HOLIDAY = "#FEE2E2";        // Soft Red/Pink
    public static final String COLOR_PAID_LEAVE = "#D1FAE5";      // Soft Mint Green
    public static final String COLOR_UNPAID_LEAVE = "#CFFAFE";    // Soft Cyan
    public static final String COLOR_SICKNESS = "#EDE9FE";        // Soft Purple
    public static final String COLOR_BIRTH = "#DBEAFE";           // Soft Blue
    public static final String COLOR_DEATH = "#FFEDD5";           // Soft Orange
    public static final String COLOR_ABSENT = "#E2E8F0";          // Neutral grey: reason hidden (RG-04)
    public static final String COLOR_PENDING = "#FEF3C7";         // Soft Amber

    /** RG-04 : seuls le manager et les RH voient ces motifs. */
    private static final Set<TypeAbsence> MOTIFS_CONFIDENTIELS =
            EnumSet.of(TypeAbsence.MALADIE, TypeAbsence.CONGE_NAISSANCE, TypeAbsence.CONGE_DECES);

    private static final List<StatutDemande> STATUTS_AFFICHES =
            List.of(StatutDemande.APPROUVEE, StatutDemande.EN_ATTENTE);

    private final DemandeRepository demandeRepository;
    private final JourFerieRepository jourFerieRepository;
    private final EquipeRepository equipeRepository;

    public CalendarService(DemandeRepository demandeRepository, JourFerieRepository jourFerieRepository,
            EquipeRepository equipeRepository) {
        this.demandeRepository = demandeRepository;
        this.jourFerieRepository = jourFerieRepository;
        this.equipeRepository = equipeRepository;
    }

    /**
     * Retrieves calendar events (public holidays + approved and pending absences) from the database.
     * Applies privacy filtering based on the viewer's role and filters by team.
     *
     * @param teamId The team identifier (null for all teams)
     * @param role The role of the connected user ("EMPLOYE", "MANAGER", "RH")
     * @return List of CalendarEventDto objects ready for calendar
     */
    public List<CalendarEventDto> getCalendarEvents(Long teamId, String role) {
        boolean isPrivileged = "MANAGER".equalsIgnoreCase(role) || "RH".equalsIgnoreCase(role);

        List<CalendarEventDto> events = new ArrayList<>();
        for (JourFerie ferie : jourFerieRepository.findAll()) {
            events.add(new CalendarEventDto(ferie.getId(), ferie.getLibelle() + " (Férié)",
                    ferie.getDate().toString(), ferie.getDate().plusDays(1).toString(), COLOR_HOLIDAY, true));
        }

        List<Demande> demandes = teamId == null
                ? demandeRepository.findAvecEmployeByStatutIn(STATUTS_AFFICHES)
                : demandeRepository.findAvecEmployeByEquipeIdAndStatutIn(teamId, STATUTS_AFFICHES);
        for (Demande demande : demandes) {
            events.add(versEvenement(demande, isPrivileged));
        }
        return events;
    }

    /** Teams offered in the calendar filter. */
    public List<EquipeOptionDto> getEquipes() {
        return equipeRepository.findAll().stream()
                .map(equipe -> new EquipeOptionDto(equipe.getId(), equipe.getNom()))
                .toList();
    }

    private CalendarEventDto versEvenement(Demande demande, boolean isPrivileged) {
        boolean masque = !isPrivileged && MOTIFS_CONFIDENTIELS.contains(demande.getType());
        boolean enAttente = demande.getStatut() == StatutDemande.EN_ATTENTE;
        Employe employe = demande.getEmploye();

        String motif = masque ? "Absent" : libelle(demande.getType());
        String titre = (enAttente ? "🕒 " : "✔ ") + employe.getPrenom() + " " + employe.getNom() + " - " + motif
                + (enAttente ? " (en attente)" : "");
        // The color must not reveal a hidden reason
        String couleur = enAttente ? COLOR_PENDING : masque ? COLOR_ABSENT : couleur(demande.getType());

        return new CalendarEventDto(demande.getId(), titre, demande.getDateDebut().toString(),
                demande.getDateFin().plusDays(1).toString(), // FullCalendar end date is exclusive
                couleur, true);
    }

    private static String libelle(TypeAbsence type) {
        return switch (type) {
            case CONGE_PAYE -> "Congé payé";
            case CONGE_SANS_SOLDE -> "Congé sans solde";
            case MALADIE -> "Maladie";
            case CONGE_NAISSANCE -> "Congé de naissance";
            case CONGE_DECES -> "Congé de décès";
        };
    }

    private static String couleur(TypeAbsence type) {
        return switch (type) {
            case CONGE_PAYE -> COLOR_PAID_LEAVE;
            case CONGE_SANS_SOLDE -> COLOR_UNPAID_LEAVE;
            case MALADIE -> COLOR_SICKNESS;
            case CONGE_NAISSANCE -> COLOR_BIRTH;
            case CONGE_DECES -> COLOR_DEATH;
        };
    }
}
