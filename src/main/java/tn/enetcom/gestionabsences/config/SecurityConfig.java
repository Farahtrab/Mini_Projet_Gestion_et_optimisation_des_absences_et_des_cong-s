package tn.enetcom.gestionabsences.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;

import tn.enetcom.gestionabsences.service.auth.AccesDemandes;

@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, AccesDemandes acces) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/login.html", "/acces-refuse.html",
                                 "/css/**", "/js/**", "/favicon.png").permitAll()

                .requestMatchers("/pages/employes.html", "/pages/equipes.html",
                                 "/pages/jours-feries.html", "/pages/journal.html",
                                 "/employees", "/teams", "/holidays", "/logs").hasRole("RH")

                .requestMatchers("/pages/optimisation.html", "/optimize").hasRole("MANAGER")

                .requestMatchers("/pages/validations.html", "/pages/statistiques.html",
                                 "/approvals", "/stats").hasAnyRole("MANAGER", "RH")

                .requestMatchers("/pages/mes-demandes.html",
                                 "/pages/mon-calendrier.html",
                                 "/mine", "/my-calendar").hasAnyRole("EMPLOYE", "MANAGER")

                .requestMatchers(HttpMethod.GET, "/api/equipes/**", "/api/jours-feries/**").authenticated()
                .requestMatchers("/api/utilisateurs/**", "/api/employes/**", "/api/equipes/**",
                                 "/api/jours-feries/**", "/api/journal/**", "/api/validations-rh/**").hasRole("RH")
                .requestMatchers("/api/optimisation/**", "/api/validations/**").hasRole("MANAGER")
                .requestMatchers("/api/statistiques/**").hasAnyRole("MANAGER", "RH")

                // Approuver ou refuser passe par /api/validations (règles, mail et journal) : ce second chemin
                // (binôme B) permettrait à un manager de valider sa propre demande.
                .requestMatchers(HttpMethod.PUT, "/api/demandes/*/approuver", "/api/demandes/*/refuser").denyAll()

                // Demandes : un collègue ne voit ni n'annule la demande d'un autre (justificatif confidentiel).
                .requestMatchers(HttpMethod.GET, "/api/demandes").hasRole("RH")
                .requestMatchers(HttpMethod.GET, "/api/demandes/calculer-duree").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/demandes/employe/{id:\\d+}").access((compte, requete) ->
                    new AuthorizationDecision(acces.peutLireEmploye(compte.get(), requete.getVariables().get("id"))))
                .requestMatchers(HttpMethod.GET, "/api/demandes/{id:\\d+}", "/api/demandes/{id:\\d+}/*").access((compte, requete) ->
                    new AuthorizationDecision(acces.peutLire(compte.get(), requete.getVariables().get("id"))))
                .requestMatchers(HttpMethod.PATCH, "/api/demandes/{id:\\d+}/annuler").access((compte, requete) ->
                    new AuthorizationDecision(acces.peutAnnuler(compte.get(), requete.getVariables().get("id"))))

                .anyRequest().authenticated())
            .formLogin(form -> form
                .loginPage("/login.html")
                .loginProcessingUrl("/login")
                // Après connexion : RH et managers arrivent sur leur écran, les autres sur l'accueil.
                .successHandler((request, response, authentication) -> {
                    var roles = authentication.getAuthorities().stream()
                        .map(a -> a.getAuthority()).toList();
                    if (roles.contains("ROLE_RH")) {
                        response.sendRedirect("/pages/employes.html");
                    } else if (roles.contains("ROLE_MANAGER")) {
                        response.sendRedirect("/pages/validations.html");
                    } else {
                        response.sendRedirect("/index.html");
                    }
                })
                .failureUrl("/login.html?error")
                .permitAll())
            .exceptionHandling(e -> e
                .defaultAuthenticationEntryPointFor(
                    new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
                    request -> request.getRequestURI().startsWith("/api/"))
                .accessDeniedHandler((request, response, ex) -> {
                    if (request.getRequestURI().startsWith("/api/")) {
                        response.sendError(403);
                    } else {
                        response.sendRedirect("/acces-refuse.html");
                    }
                }))
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login.html"));
        return http.build();
    }
}
