# Interface Utilisateur — Projet Présence (Gestion des Absences)

Ce dossier `static/` regroupe l'ensemble des écrans de l'application conçus sur Figma pour harmoniser le design de toute l'équipe.

## 1. Structure des dossiers

- **`index.html`** : Point d'entrée de l'application (tableau de bord et navigation).
- **`pages/`** : L'ensemble des 14 vues HTML pré-construites :
  - `nouvelle-demande.html` (Binôme B - Formulaire de demande)
  - `mes-demandes.html` (Binôme B - Historique et annulation)
  - `validations.html` (Binôme A & B - Validation manager et RH)
  - `calendrier-equipe.html` & `mon-calendrier.html` (Binôme C)
  - `optimisation.html` & `statistiques.html` (Binôme C & A)
  - `employes.html`, `equipes.html`, `jours-feries.html`, `journal.html`, `emails.html` (Binôme A)
- **`src/styles/`** : Feuilles de styles communes (`design.css`, `app.css`).
- **`src/js/`** : Logique JavaScript modulaire :
  - `pages/requests.js` : Gestion des demandes d'absence (branchée sur `DemandeController`).
  - `store.js` & `ui.js` : Composants graphiques et gestion d'état.

## 2. Accès dans le navigateur

Lorsque Spring Boot est lancé, l'application est accessible directement sur :
 `http://localhost:8080/`
