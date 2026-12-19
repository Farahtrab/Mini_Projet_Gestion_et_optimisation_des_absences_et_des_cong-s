USE absences;

-- 1. Désactiver temporairement les contraintes de clés étrangères
SET FOREIGN_KEY_CHECKS = 0;

-- 2. Vider toutes les tables
TRUNCATE TABLE demande;
TRUNCATE TABLE employe;
TRUNCATE TABLE jour_ferie;
TRUNCATE TABLE equipe;

-- 3. Réactiver les contraintes de clés étrangères
SET FOREIGN_KEY_CHECKS = 1;

-- 4. Réinsérer les données initiales du Scénario 1

-- Équipes
INSERT INTO equipe (id, nom, effectif_minimal) VALUES
(1, 'Support', 4),
(2, 'Ressources Humaines', 1);

-- Employés du Support + Omar RH
INSERT INTO employe (id, matricule, nom, prenom, email, date_embauche, solde_conge, actif, equipe_id) VALUES
(1, 'EMP-001', 'Ben Salem', 'Nadia', 'nadia.manager@entreprise.tn', '2019-01-15', 18.00, TRUE, 1),
(2, 'EMP-002', 'Martin', 'Léa', 'lea.martin@entreprise.tn', '2025-01-15', 10.00, TRUE, 1),
(3, 'EMP-003', 'Trabelsi', 'Karim', 'karim.trabelsi@entreprise.tn', '2021-01-15', 20.00, TRUE, 1),
(4, 'EMP-004', 'Dridi', 'Sonia', 'sonia.dridi@entreprise.tn', '2024-01-15', 12.00, TRUE, 1),
(5, 'EMP-005', 'Dubois', 'Paul', 'paul.dubois@entreprise.tn', '2026-01-15', 5.00, TRUE, 1),
(6, 'EMP-006', 'Gharbi', 'Omar', 'omar.rh@entreprise.tn', '2022-01-15', 25.00, TRUE, 2);

-- Rôles : Nadia est manager du Support, Omar est RH (colonne ajoutée par schema.sql)
UPDATE employe SET role = 'MANAGER' WHERE matricule = 'EMP-001';
UPDATE employe SET role = 'RH' WHERE matricule = 'EMP-006';

-- Jours fériés 2027
INSERT INTO jour_ferie (id, date, libelle) VALUES
(1, '2027-07-25', 'Fête de la République'),
(2, '2027-08-13', 'Fête de la Femme');

-- Congés passés d'août 2026 (Karim et Paul)
INSERT INTO demande (id, reference, employe_id, type_absence, date_debut, date_fin, duree, statut, justificatif_fourni, motif, date_creation, date_decision) VALUES
(1, 'DEM-2026-001', 3, 'CONGE_PAYE', '2026-08-10', '2026-08-14', 5.00, 'APPROUVEE', FALSE, 'Congé été 2026', '2026-07-01 10:00:00', '2026-07-05 14:00:00'),
(2, 'DEM-2026-002', 5, 'CONGE_PAYE', '2026-08-17', '2026-08-21', 5.00, 'APPROUVEE', FALSE, 'Congé été 2026', '2026-07-02 11:00:00', '2026-07-06 09:30:00');

