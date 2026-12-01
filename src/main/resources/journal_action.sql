-- =====================================================================
-- Journal des actions (M1, sprint 4) : qui a fait quoi, quand.
-- Aucune clé étrangère : ce fichier peut être lancé avant ou après schema.sql.
-- Identique à la table créée par Hibernate (entité JournalAction).
-- Compatible MySQL 8 / MariaDB (XAMPP). Idempotent : peut être rejoué.
-- =====================================================================

CREATE TABLE IF NOT EXISTS journal_action (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    action ENUM('ANNULATION','APPROBATION','CREATION','MODIFICATION','OPTIMISATION','REFUS','SUPPRESSION') NOT NULL,
    auteur_email VARCHAR(255) DEFAULT NULL,
    date_action DATETIME(6) NOT NULL,
    demande_id BIGINT DEFAULT NULL,
    detail VARCHAR(500) DEFAULT NULL,
    employe_email VARCHAR(255) DEFAULT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;