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
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/login.html", "/acces-refuse.html",
                                 "/css/**", "/js/**", "/favicon.png").permitAll()

                .requestMatchers("/rh.html", "/pages/employes.html", "/pages/equipes.html",
                                 "/pages/jours-feries.html", "/pages/journal.html").hasRole("RH")

                .requestMatchers("/pages/optimisation.html").hasRole("MANAGER")

                .requestMatchers("/pages/validations.html", "/pages/statistiques.html",
                                 "/pages/calendrier-equipe.html").hasAnyRole("MANAGER", "RH")

                .requestMatchers("/pages/mes-demandes.html",
                                 "/pages/mon-calendrier.html").hasAnyRole("EMPLOYE", "MANAGER")

                .requestMatchers(HttpMethod.GET, "/api/equipes/**", "/api/jours-feries/**").authenticated()
                .requestMatchers("/api/utilisateurs/**", "/api/employes/**", "/api/equipes/**",
                                 "/api/jours-feries/**", "/api/journal/**", "/api/validations-rh/**").hasRole("RH")
                .requestMatchers("/api/optimisation/**", "/api/validations/**").hasRole("MANAGER")
                .requestMatchers("/api/statistiques/**").hasAnyRole("MANAGER", "RH")

                // Approuver ou refuser une demande (chemin du binôme B) : managers et RH seulement.
                .requestMatchers(HttpMethod.PUT, "/api/demandes/*/approuver", "/api/demandes/*/refuser")
                    .hasAnyRole("MANAGER", "RH")

                .anyRequest().authenticated())
            .formLogin(form -> form
                .loginPage("/login.html")
                .loginProcessingUrl("/login")
                // Après connexion : RH et managers arrivent sur leur écran, les autres sur l'accueil.
                .successHandler((request, response, authentication) -> {
                    var roles = authentication.getAuthorities().stream()
                        .map(a -> a.getAuthority()).toList();
                    if (roles.contains("ROLE_RH")) {
                        response.sendRedirect("/rh.html");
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