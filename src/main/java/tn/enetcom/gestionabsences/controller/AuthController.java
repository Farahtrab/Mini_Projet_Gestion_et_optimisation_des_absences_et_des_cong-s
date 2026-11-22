package tn.enetcom.gestionabsences.controller;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.enetcom.gestionabsences.dto.UtilisateurInfo;

@RestController
@RequestMapping("/api")
public class AuthController {

    @GetMapping("/me")
    public UtilisateurInfo me(Authentication authentication) {
        String role = authentication.getAuthorities().stream()
            .map(a -> a.getAuthority().replace("ROLE_", ""))
            .findFirst()
            .orElse("");
        return new UtilisateurInfo(authentication.getName(), role);
    }
}