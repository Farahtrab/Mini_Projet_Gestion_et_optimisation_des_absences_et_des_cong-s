package tn.enetcom.gestionabsences.controller;

import java.util.Arrays;
import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import tn.enetcom.gestionabsences.dto.NotificationDto;
import tn.enetcom.gestionabsences.entity.enums.Role;
import tn.enetcom.gestionabsences.service.notification.NotificationEcranService;

/** Cloche : chaque compte connecté lit ses propres notifications, et seulement les siennes. */
@RestController
@RequestMapping("/api/notifications")
public class NotificationEcranController {

    private final NotificationEcranService service;

    public NotificationEcranController(NotificationEcranService service) {
        this.service = service;
    }

    @GetMapping
    public List<NotificationDto> mesNotifications(Authentication compte) {
        return service.pour(compte.getName(), role(compte));
    }

    private static Role role(Authentication compte) {
        return Arrays.stream(Role.values())
                .filter(r -> compte.getAuthorities().stream().anyMatch(a -> ("ROLE_" + r.name()).equals(a.getAuthority())))
                .findFirst()
                .orElse(Role.EMPLOYE);
    }
}
