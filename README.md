# Gestion et optimisation des absences et des congés

Application web pour déposer, valider et planifier les absences des employés : demandes, règles de gestion, calendrier d'équipe, optimisation, statistiques, journal des actions et notifications en temps réel.

Mini-projet ENET'Com, IDSD 2, équipe 4.

---

## Technologies

- **Back-end** : Java 17, Spring Boot (Web, Security, Data JPA, Mail), Maven
- **Base de données** : MySQL (XAMPP)
- **Front-end** : HTML, CSS, JavaScript
- **Sécurité** : Spring Security, mots de passe hachés avec BCrypt
- **Mails** : MailHog (fausse boîte mail, aucun envoi réel)

---

## Installation

À installer une seule fois :

1. Java 17 ou plus récent (`java -version` pour vérifier). Maven est inclus dans le projet.
2. [XAMPP](https://www.apachefriends.org/), pour MySQL et phpMyAdmin.
3. [MailHog](https://github.com/mailhog/MailHog/releases), pour voir les mails envoyés.

Puis préparer la base :

1. Dans XAMPP, démarrer **MySQL** et **Apache**. Ne pas démarrer Tomcat : il occupe le port 8080 de l'application.
2. Dans phpMyAdmin (<http://localhost/phpmyadmin>), créer une base vide nommée `absences`.
3. Lancer l'application (voir ci-dessous) : sur une base vide, elle crée les tables, les données du scénario 1 et les comptes de test.

Si une ancienne base `absences` existe déjà, importer `sql/schema.sql` puis `sql/reset.sql` (efface les données).

La connexion à MySQL (par défaut utilisateur `root`, mot de passe `0000`) se règle avec les variables d'environnement `DB_URL`, `DB_USERNAME` et `DB_PASSWORD`, ou dans `src/main/resources/application.properties`.

---

## Lancement

1. Démarrer **MySQL** dans XAMPP.
2. Lancer **MailHog**. Les mails se lisent sur <http://localhost:8025>.
3. À la racine du projet :

   ```bash
   # Windows
   .\mvnw.cmd spring-boot:run

   # Mac / Linux
   ./mvnw spring-boot:run
   ```

4. Ouvrir <http://localhost:8080>. Pour arrêter : `Ctrl + C`.

Lancer les tests (MySQL démarré, comptes de test importés) : `.\mvnw.cmd test`

### Base Supabase (PostgreSQL)

Dans PowerShell, avec les valeurs de Supabase (bouton **Connect**, **Session pooler**, port 5432) :

```powershell
$env:SPRING_PROFILES_ACTIVE = "supabase"
$env:SUPABASE_DB_URL = "jdbc:postgresql://<hôte>:5432/postgres?sslmode=require"
$env:SUPABASE_DB_USERNAME = "<utilisateur>"
$env:SUPABASE_DB_PASSWORD = "<mot de passe>"
.\mvnw.cmd spring-boot:run
```

Par défaut, le démarrage ne modifie ni les tables ni les données : il s'arrête si une table manque. Avec `$env:DEMO_SEED = "true"`, il crée les tables et colonnes manquantes et remplit seulement les tables vides. Ne jamais écrire le mot de passe dans un fichier du projet.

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

Pour rejouer les scénarios depuis le début, importer de nouveau `sql/reset.sql` dans la base `absences`.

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
├── application.properties  # Base de données et mails
├── schema.sql, data.sql    # Tables et données initiales (lancés au démarrage)
├── static/                 # CSS et JavaScript
└── templates/              # Pages HTML

sql/reset.sql               # Remise à zéro (lancé à la main)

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
