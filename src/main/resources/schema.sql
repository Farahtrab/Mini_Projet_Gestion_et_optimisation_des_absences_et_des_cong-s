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
    equipe_id BIGINT NOT NULL,
    CONSTRAINT fk_employe_equipe FOREIGN KEY (equipe_id) REFERENCES equipe(id) ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT chk_solde_conge CHECK (solde_conge >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. Table des jours fériés tunisiens
CREATE TABLE IF NOT EXISTS jour_ferie (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    date DATE NOT NULL UNIQUE,
    libelle VARCHAR(100) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
