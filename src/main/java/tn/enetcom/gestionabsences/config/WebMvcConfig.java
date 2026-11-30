package tn.enetcom.gestionabsences.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // Permet à Spring Boot de servir les fichiers HTML placés dans templates/
        // ainsi que les ressources statiques (css, js, favicon) placées dans static/
        registry.addResourceHandler("/**")
                .addResourceLocations("classpath:/static/", "classpath:/templates/");
    }

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addViewController("/").setViewName("forward:/index.html");
        registry.addViewController("/dashboard").setViewName("forward:/pages/dashboard.html");
        registry.addViewController("/new").setViewName("forward:/pages/nouvelle-demande.html");
        registry.addViewController("/mine").setViewName("forward:/pages/mes-demandes.html");
        registry.addViewController("/approvals").setViewName("forward:/pages/validations.html");
        registry.addViewController("/my-calendar").setViewName("forward:/pages/mon-calendrier.html");
        registry.addViewController("/optimize").setViewName("forward:/pages/optimisation.html");
        registry.addViewController("/stats").setViewName("forward:/pages/statistiques.html");
        registry.addViewController("/employees").setViewName("forward:/pages/employes.html");
        registry.addViewController("/teams").setViewName("forward:/pages/equipes.html");
        registry.addViewController("/holidays").setViewName("forward:/pages/jours-feries.html");
        registry.addViewController("/logs").setViewName("forward:/pages/journal.html");
        registry.addViewController("/mails").setViewName("forward:/pages/emails.html");
        registry.addViewController("/profile").setViewName("forward:/pages/profil.html");
    }
}
