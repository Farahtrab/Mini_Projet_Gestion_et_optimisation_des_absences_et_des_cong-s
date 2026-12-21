# Gestion et optimisation des absences et des congés

Application web pour déposer, valider et planifier les absences des employés : demandes, règles de gestion, calendrier d'équipe, optimisation, statistiques, journal des actions et notifications en temps réel.

Mini-projet ENET'Com, IDSD 2, équipe 4.

---

## Vidéo de démonstration

[Voir la démo sur Google Drive](https://drive.google.com/drive/folders/11WbqYl7mXPw7PJk1F45jCt1fAch-PGoL) : les 7 scénarios du sujet, puis les 5 options (`demo-gestion-absences-v3.mp4`).

---

## Technologies

- **Back-end** : Java 17, Spring Boot (Web, Security, Data JPA, Mail), Maven
- **Base de données** : PostgreSQL (Supabase)
- **Front-end** : HTML, CSS, JavaScript
- **Sécurité** : Spring Security, mots de passe hachés avec BCrypt
- **Mails** : MailHog (fausse boîte mail, aucun envoi réel)

---

## Installation

À installer une seule fois :

1. Java 17 ou plus récent (`java -version` pour vérifier). Maven est inclus dans le projet.
2. [MailHog](https://github.com/mailhog/MailHog/releases), pour voir les mails envoyés.

Puis préparer la base Supabase, **une seule fois pour toute l'équipe** :

1. Faire une sauvegarde de la base.
2. Dans Supabase -> **SQL Editor**, exécuter `sql/migration-supabase.sql`. Il crée la table des comptes et complète le journal des actions, sans rien supprimer.

L'adresse et les identifiants de la base sont dans `src/main/resources/application-supabase.properties`.

Après cette étape, toute l'équipe utilise la version fusionnée : les anciennes versions écrivent dans le journal des actions que la nouvelle ne sait pas lire.

---

## Lancement

1. Lancer **MailHog**. Les mails se lisent sur <http://localhost:8025>.
2. À la racine du projet, dans PowerShell :

   ```powershell
   $env:SPRING_PROFILES_ACTIVE = "supabase"
   .\mvnw.cmd spring-boot:run
   ```

3. Ouvrir <http://localhost:8080>. Pour arrêter : `Ctrl + C`.

Au démarrage, l'application ajoute les tables ou colonnes manquantes et remplit les tables **entièrement vides** avec les données du scénario 1. Le premier démarrage ajoute ainsi les 6 comptes de test.

**Tests** : ne pas les lancer sur la base Supabase partagée, car ils écrivent dans la base. Utiliser une base PostgreSQL locale vide :

```powershell
$env:SPRING_PROFILES_ACTIVE = "supabase"
$env:SUPABASE_DB_URL = "jdbc:postgresql://localhost:5432/<base locale>"
$env:SUPABASE_DB_USERNAME = "<utilisateur local>"
$env:SUPABASE_DB_PASSWORD = "<mot de passe local>"
.\mvnw.cmd test
```

---

## Comptes de test

Mot de passe commun : `password`

| Compte | Rôle | Équipe | Solde de départ |
| --- | --- | --- | --- |
| `omar.rh@entreprise.tn` | RH | Ressources Humaines | 25 jours |
| `nadia.manager@entreprise.tn` | Manager | Support | 18 jours |
| `lea.martin@entreprise.tn` | Employé | Support | 10 jours |
| `karim.trabelsi@entreprise.tn` | Employé | Support | 20 jours |
| `sonia.dridi@entreprise.tn` | Employé | Support | 12 jours |
| `paul.dubois@entreprise.tn` | Employé | Support | 5 jours |

## Rôles

| Rôle | Accès |
| --- | --- |
| Employé | Ses demandes, son calendrier, calendrier de son équipe (une absence confidentielle d'un collègue y est affichée « Absent », sans motif) |
| Manager | Comme l'employé, plus : validation des demandes de son équipe, alerte d'effectif minimal et dates alternatives, optimisation et comparaison, export .ics, statistiques de son équipe |
| RH | Employés, équipes, jours fériés, journal des actions, statistiques, calendriers, validation des demandes des managers, saisie d'un congé déjà pris |

Un manager ne valide jamais sa propre demande : elle est traitée par les RH.

La cloche prévient le valideur quand une demande arrive et l'employé quand la décision est prise. Elle se met à jour toutes les 10 secondes, sans recharger la page.

---

## Remise à zéro

`sql/reset.sql` est écrit pour MySQL et ne fonctionne pas sur Supabase. Il sert seulement à une base MySQL locale.

> **Attention :** ce script efface toutes les données de la base, puis remet les données de départ du scénario 1.

---

## Structure du projet

```text
src/main/java/tn/enetcom/gestionabsences/
├── config/           # Sécurité (rôles, règles d'accès) et pages
├── controller/       # API REST appelées par les pages
├── dto/              # Données échangées avec les pages
├── entity/           # Tables de la base
│   └── enums/        # Rôles, types d'absence, statuts, actions du journal
├── repository/       # Accès à la base (Spring Data JPA)
└── service/          # Règles de gestion
    ├── auth/         # Connexion
    ├── journal/      # Journal des actions
    └── notification/ # Mails et notifications de la cloche

src/main/resources/
├── application.properties           # Mails
├── application-supabase.properties  # Base de données Supabase
├── static/                 # CSS et JavaScript
└── templates/              # Pages HTML

sql/migration-supabase.sql  # À exécuter une fois dans Supabase

src/test/java/              # Tests (accès par rôle, sécurité, notifications)
```

---

## Branches Git

```text
main                                          → protégée, code validé seulement
feature/binome-a-auth-security                → binôme A (M1, M2)
feature/binome-b-règles-de-gestion-et-conflits → binôme B (M3, M4)
feature/binome-c-calendar-optimization        → binôme C (M5, M6)
```

> Ne jamais pousser directement sur `main` : travailler sur sa branche, puis ouvrir une pull request.
