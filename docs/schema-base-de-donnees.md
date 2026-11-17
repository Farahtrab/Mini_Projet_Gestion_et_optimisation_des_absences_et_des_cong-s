# Schéma de la Base de Données — `absences`


---

## 1. Diagramme Entité-Association

```mermaid
erDiagram
    EQUIPE ||--o{ EMPLOYE : "appartient a"
    EMPLOYE ||--o{ DEMANDE : "depose"
    
    EQUIPE {
        bigint id PK
        varchar nom UK
        int effectif_minimal
    }

    EMPLOYE {
        bigint id PK
        varchar matricule UK
        varchar nom
        varchar prenom
        varchar email UK
        date date_embauche
        decimal solde_conge
        boolean actif
        bigint equipe_id FK
    }

    JOUR_FERIE {
        bigint id PK
        date date UK
        varchar libelle
    }

    DEMANDE {
        bigint id PK
        varchar reference UK
        bigint employe_id FK
        varchar type_absence
        date date_debut
        date date_fin
        decimal duree
        varchar statut
        boolean justificatif_fourni
        varchar reference_justificatif
        text motif
        datetime date_creation
        datetime date_decision
        text commentaire_decision
    }
```

---

## 2. Dictionnaire des Données et Description des Tables

### Table 1 : `equipe`
Cette table regroupe les différentes équipes de l'entreprise (ex : Support, Développement). Chaque équipe définit une règle stricte d'effectif minimal de présence.

| Attribut (Colonne SQL) | Type SQL | Équivalent Java | Contraintes | Description fonctionnelle |
|---|---|---|---|---|
| `id` | `BIGINT` | `Long` | `PRIMARY KEY`, `AUTO_INCREMENT` | Identifiant technique unique de l'équipe. |
| `nom` | `VARCHAR(100)` | `String` | `NOT NULL`, `UNIQUE` | Nom de l'équipe (ex : "Support"). |
| `effectif_minimal` | `INT` | `Integer` | `NOT NULL`, `CHECK (>= 0)` | Nombre minimum de collaborateurs devant obligatoirement être présents chaque jour ouvré. |

---

### Table 2 : `employe`
Cette table stocke les collaborateurs de l'entreprise.

| Attribut (Colonne SQL) | Type SQL | Équivalent Java | Contraintes | Description fonctionnelle |
|---|---|---|---|---|
| `id` | `BIGINT` | `Long` | `PRIMARY KEY`, `AUTO_INCREMENT` | Identifiant technique unique de l'employé. |
| `matricule` | `VARCHAR(30)` | `String` | `NOT NULL`, `UNIQUE` | Code matricule unique de l'employé (ex : "EMP-001"). |
| `nom` | `VARCHAR(100)` | `String` | `NOT NULL` | Nom de famille de l'employé (ex : "Ben Salem"). |
| `prenom` | `VARCHAR(100)` | `String` | `NOT NULL` | Prénom de l'employé (ex : "Nadia", "Léa", "Paul"). |
| `email` | `VARCHAR(150)` | `String` | `NOT NULL`, `UNIQUE` | Adresse e-mail professionnelle (sert aussi pour les notifications). |
| `date_embauche` | `DATE` | `LocalDate` | `NOT NULL` | Date de recrutement, utilisée pour calculer l'ancienneté (`Period.between`). |
| `solde_conge` | `DECIMAL(5,2)` | `BigDecimal` | `NOT NULL`, `DEFAULT 0.00`, `CHECK (>= 0)` | Solde disponible en jours de congés payés. Seuls les congés payés approuvés décomptent ce solde. |
| `actif` | `BOOLEAN` | `Boolean` | `NOT NULL`, `DEFAULT TRUE` | Indique si le collaborateur fait toujours partie des effectifs de l'entreprise. |
| `equipe_id` | `BIGINT` | `Equipe` | `NOT NULL`, `FOREIGN KEY` vers `equipe(id)` | Identifiant de l'équipe à laquelle appartient l'employé. |

---

### Table 3 : `jour_ferie`
Cette table enregistre les jours fériés tunisiens (fêtes civiles fixes et fêtes religieuses lunaires saisies chaque année par les RH).

| Attribut (Colonne SQL) | Type SQL | Équivalent Java | Contraintes | Description fonctionnelle |
|---|---|---|---|---|
| `id` | `BIGINT` | `Long` | `PRIMARY KEY`, `AUTO_INCREMENT` | Identifiant technique unique. |
| `date` | `DATE` | `LocalDate` | `NOT NULL`, `UNIQUE` | Date exacte du jour férié (ex : "2027-07-25", "2027-08-13"). |
| `libelle` | `VARCHAR(100)` | `String` | `NOT NULL` | Désignation du jour férié (ex : "Fête de la République", "Fête de la Femme"). |

---

### Table 4 : `demande` (Cœur de métier du Binôme B)
Cette table stocke l'intégralité des demandes d'absence et de congé déposées par les employés.

| Attribut (Colonne SQL) | Type SQL | Équivalent Java | Contraintes | Description fonctionnelle |
|---|---|---|---|---|
| `id` | `BIGINT` | `Long` | `PRIMARY KEY`, `AUTO_INCREMENT` | **Clé primaire technique** : numéro unique généré par la base (1, 2, 3...) pour les jointures et clés étrangères. |
| `reference` | `VARCHAR(30)` | `String` | `NOT NULL`, `UNIQUE` | **Référence métier lisible** de la demande (ex : "DEM-2027-001"), unique dans tout le système. |
| `employe_id` | `BIGINT` | `Employe` | `NOT NULL`, `FOREIGN KEY` vers `employe(id)` | Référence vers l'employé qui a déposé cette demande. |
| `type_absence` | `VARCHAR(30)` | `TypeAbsence` *(Enum)* | `NOT NULL` | Type parmi : `CONGE_PAYE`, `CONGE_SANS_SOLDE`, `MALADIE`, `CONGE_NAISSANCE`, `CONGE_DECES`. |
| `date_debut` | `DATE` | `LocalDate` | `NOT NULL` | Date du premier jour d'absence demandé (inclus). |
| `date_fin` | `DATE` | `LocalDate` | `NOT NULL`, `CHECK (date_fin >= date_debut)` | Date du dernier jour d'absence demandé (inclus). |
| `duree` | `DECIMAL(5,2)` | `BigDecimal` | `NOT NULL`, `CHECK (duree > 0)` | Nombre total de **jours ouvrés** (du lundi au vendredi, hors week-ends et jours fériés tunisiens). |
| `statut` | `VARCHAR(20)` | `StatutDemande` *(Enum)* | `NOT NULL`, `DEFAULT 'EN_ATTENTE'` | Statut du cycle de vie : `EN_ATTENTE`, `APPROUVEE`, `REFUSEE`, `ANNULEE`. |
| `justificatif_fourni` | `BOOLEAN` | `Boolean` | `NOT NULL`, `DEFAULT FALSE` | **Case à cocher** dans le formulaire. Obligatoire à `TRUE` pour maladie, naissance et décès. |
| `reference_justificatif` | `VARCHAR(255)` | `String` | `NULL` | Référence textuelle du document justificatif (ex : "Certificat médical Dr. Trabelsi"). **Strictement confidentiel** (visible uniquement par le Manager et les RH). |
| `motif` | `TEXT` | `String` | `NULL` | Description libre ou raison optionnelle donnée par l'employé (ex : "Vacances en famille", "Grippe saisonnière"). |
| `date_creation` | `DATETIME` | `LocalDateTime` | `NOT NULL`, `DEFAULT CURRENT_TIMESTAMP` | Date et heure de soumission de la demande. Sert au traitement par ordre d'arrivée. |
| `date_decision` | `DATETIME` | `LocalDateTime` | `NULL` | Date et heure où le manager (ou les RH) a validé ou refusé la demande. |
| `commentaire_decision` | `TEXT` | `String` | `NULL` | Motif du refus ou note explicative saisie par le manager lors de la prise de décision. |

