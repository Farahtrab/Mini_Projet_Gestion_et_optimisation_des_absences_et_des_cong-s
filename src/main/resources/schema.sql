-- =====================================================================
-- Schéma M2 (sprint 2) : équipes, employés, jours fériés.
-- Tables identiques au schéma commun du binôme B (sql/schema.sql).
-- Compatible MySQL 8 / MariaDB (XAMPP). Idempotent : peut être rejoué.
-- =====================================================================

-- 1. Table des équipes
CREATE TABLE IF NOT EXISTS equipe (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    nom VARCHAR(100) NOT NULL UNIQUE,
    effectif_minimal INT NOT NULL DEFAULT 1,
    CONSTRAINT chk_effectif_minimal CHECK (effectif_minimal >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. Table des employés
CREATE TABLE IF NOT EXISTS employe (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    matricule VARCHAR(30) NOT NULL UNIQUE,
    nom VARCHAR(100) NOT NULL,
    prenom VARCHAR(100) NOT NULL,
    email VARCHAR(150) NOT NULL UNIQUE,
    date_embauche DATE NOT NULL,
    solde_conge DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    actif BOOLEAN NOT NULL DEFAULT TRUE,
    role VARCHAR(20) NOT NULL DEFAULT 'EMPLOYE',
    equipe_id BIGINT NOT NULL,
    CONSTRAINT fk_employe_equipe FOREIGN KEY (equipe_id) REFERENCES equipe(id) ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT chk_solde_conge CHECK (solde_conge >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2 bis. Rôle de l'employé (EMPLOYE, MANAGER, RH) : ajouté aux bases créées avant cette colonne.
--        À l'ajout, Nadia devient MANAGER et Omar RH (scénario 1) ; ensuite le script ne touche plus aux rôles.
SET @role_absent = (SELECT COUNT(*) = 0 FROM information_schema.columns
                    WHERE table_schema = DATABASE() AND table_name = 'employe' AND column_name = 'role');
SET @requete = IF(@role_absent, 'ALTER TABLE employe ADD COLUMN role VARCHAR(20) NOT NULL DEFAULT ''EMPLOYE'' AFTER actif', 'DO 0');
PREPARE ajout_role FROM @requete;
EXECUTE ajout_role;
DEALLOCATE PREPARE ajout_role;
SET @requete = IF(@role_absent, 'UPDATE employe SET role = CASE email WHEN ''nadia.manager@entreprise.tn'' THEN ''MANAGER'' WHEN ''omar.rh@entreprise.tn'' THEN ''RH'' ELSE ''EMPLOYE'' END', 'DO 0');
PREPARE roles_scenario FROM @requete;
EXECUTE roles_scenario;
DEALLOCATE PREPARE roles_scenario;

-- 3. Table des jours fériés tunisiens
CREATE TABLE IF NOT EXISTS jour_ferie (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    date DATE NOT NULL UNIQUE,
    libelle VARCHAR(100) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 4. Table des demandes d'absence (Binôme B)
CREATE TABLE IF NOT EXISTS demande (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    reference VARCHAR(30) NOT NULL UNIQUE,
    employe_id BIGINT NOT NULL,
    type_absence VARCHAR(30) NOT NULL,
    date_debut DATE NOT NULL,
    date_fin DATE NOT NULL,
    duree DECIMAL(5,2) NOT NULL,
    statut VARCHAR(20) NOT NULL DEFAULT 'EN_ATTENTE',
    justificatif_fourni BOOLEAN NOT NULL DEFAULT FALSE,
    reference_justificatif VARCHAR(255) NULL,
    motif TEXT NULL,
    date_creation DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    date_decision DATETIME NULL,
    commentaire_decision TEXT NULL,
    CONSTRAINT fk_demande_employe FOREIGN KEY (employe_id) REFERENCES employe(id) ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT chk_demande_dates CHECK (date_fin >= date_debut),
    CONSTRAINT chk_demande_duree CHECK (duree > 0),
    CONSTRAINT chk_demande_statut CHECK (statut IN ('EN_ATTENTE', 'APPROUVEE', 'REFUSEE', 'ANNULEE')),
    INDEX idx_demande_dates (date_debut, date_fin),
    INDEX idx_demande_statut (statut),
    INDEX idx_demande_employe (employe_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 5. Comptes de connexion : mots de passe hachés avec BCrypt (Binôme A)
CREATE TABLE IF NOT EXISTS utilisateur (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    email VARCHAR(255) NOT NULL UNIQUE,
    mot_de_passe_hash VARCHAR(255) NOT NULL,
    role ENUM('EMPLOYE','MANAGER','RH') NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 6. Journal des actions (Binôme A)
CREATE TABLE IF NOT EXISTS journal_action (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    action ENUM('ANNULATION','APPROBATION','CREATION','MODIFICATION','OPTIMISATION','REFUS','SUPPRESSION') NOT NULL,
    auteur_email VARCHAR(255) DEFAULT NULL,
    date_action DATETIME(6) NOT NULL,
    demande_id BIGINT DEFAULT NULL,
    detail VARCHAR(500) DEFAULT NULL,
    employe_email VARCHAR(255) DEFAULT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
