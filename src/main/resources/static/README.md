# Architecture Frontend — Projet Présence (Gestion des Absences)

Ce projet est organisé selon l'architecture standard convenue par l'équipe :

## 1. Structure des répertoires

### `src/main/resources/templates/` (Fichiers HTML)
- **`index.html`** : Page d'accueil / Tableau de bord.
- **`pages/`** : L'ensemble des 14 vues HTML pré-construites :
  - `nouvelle-demande.html` (Binôme B - Formulaire de demande)
  - `mes-demandes.html` (Binôme B - Historique et annulation)
  - `validations.html` (Binôme A & B - Validation manager et RH)
  - `calendrier-equipe.html` & `mon-calendrier.html` (Binôme C)
  - `optimisation.html` & `statistiques.html` (Binôme C & A)
  - `employes.html`, `equipes.html`, `jours-feries.html`, `journal.html`, `emails.html` (Binôme A)

### `src/main/resources/static/` (Ressources statiques)
- **`css/`** : Feuilles de styles communes (`design.css`, `app.css`).
- **`js/`** : Logique JavaScript modulaire :
  - `app.js` : Routeur principal.
  - `pages/requests.js` : Logique des demandes d'absence (branchée sur `DemandeController`).
  - `pages/admin.js`, `pages/planning.js`, `pages/dashboard.js`, `pages/profile.js`.
  - `core.js`, `store.js`, `ui.js`, `charts.js`, `common.js`.
- **`favicon.png`** : Icône de l'application.

## 2. Configuration Spring Boot (`WebMvcConfig`)

Grâce à `WebMvcConfig.java`, Spring Boot distribue automatiquement :
- Les pages HTML depuis `templates/` (ex : `http://localhost:8080/index.html` ou `http://localhost:8080/pages/nouvelle-demande.html`)
- Les styles depuis `static/css/` (ex : `/css/design.css`)
- Les scripts depuis `static/js/` (ex : `/js/app.js`)
