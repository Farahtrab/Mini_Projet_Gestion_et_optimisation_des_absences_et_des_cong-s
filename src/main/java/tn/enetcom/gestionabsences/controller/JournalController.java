package tn.enetcom.gestionabsences.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import tn.enetcom.gestionabsences.dto.JournalActionDto;
import tn.enetcom.gestionabsences.entity.JournalAction;
import tn.enetcom.gestionabsences.entity.enums.TypeAction;
import tn.enetcom.gestionabsences.service.journal.JournalService;

/** Journal des actions, consultable par les RH (accès réservé au rôle RH, voir SecurityConfig). */
@RestController
@RequestMapping("/api/journal")
public class JournalController {

    private final JournalService service;

    public JournalController(JournalService service) {
        this.service = service;
    }

    /**
     * GET /api/journal                         : tout le journal
     * GET /api/journal?employe=lea.martin@...   : filtré par employé
     * GET /api/journal?action=APPROBATION       : filtré par type d'action
     */
    @GetMapping
    public List<JournalActionDto> consulter(
            @RequestParam(required = false) String employe,
            @RequestParam(required = false) TypeAction action) {
        return service.consulter(employe, action).stream().map(JournalController::versDto).toList();
    }

    private static JournalActionDto versDto(JournalAction j) {
        return new JournalActionDto(j.getId(), j.getDateAction(), j.getAuteurEmail(),
                j.getAction().name(), j.getEmployeEmail(), j.getDemandeId(), j.getDetail());
    }
}