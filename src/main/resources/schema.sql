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
