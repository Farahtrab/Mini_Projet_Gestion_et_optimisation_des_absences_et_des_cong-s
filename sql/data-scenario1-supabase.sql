-- Script de peuplement PostgreSQL / Supabase (Scénario 1)
-- À exécuter dans Supabase -> SQL Editor -> Run

-- 1. Équipes de l'entreprise
INSERT INTO equipe (id, nom, effectif_minimal) VALUES
(1, 'Support', 4),
(2, 'Ressources Humaines', 1)
ON CONFLICT (id) DO NOTHING;

-- 2. Employés (avec leur rôle)
INSERT INTO employe (id, matricule, nom, prenom, email, date_embauche, solde_conge, actif, equipe_id, role) VALUES
(1, 'EMP-001', 'Ben Salem', 'Nadia', 'nadia.manager@entreprise.tn', '2019-01-15', 18.00, TRUE, 1, 'MANAGER'),
(2, 'EMP-002', 'Martin', 'Léa', 'lea.martin@entreprise.tn', '2025-01-15', 10.00, TRUE, 1, 'EMPLOYE'),
(3, 'EMP-003', 'Trabelsi', 'Karim', 'karim.trabelsi@entreprise.tn', '2021-01-15', 20.00, TRUE, 1, 'EMPLOYE'),
(4, 'EMP-004', 'Dridi', 'Sonia', 'sonia.dridi@entreprise.tn', '2024-01-15', 12.00, TRUE, 1, 'EMPLOYE'),
(5, 'EMP-005', 'Dubois', 'Paul', 'paul.dubois@entreprise.tn', '2026-01-15', 5.00, TRUE, 1, 'EMPLOYE'),
(6, 'EMP-006', 'Gharbi', 'Omar', 'omar.rh@entreprise.tn', '2022-01-15', 25.00, TRUE, 2, 'RH')
ON CONFLICT (id) DO NOTHING;

-- 3. Jours fériés tunisiens de l'année 2027 (Scénario 1)
INSERT INTO jour_ferie (id, date, libelle) VALUES
(1, '2027-07-25', 'Fête de la République'),
(2, '2027-08-13', 'Fête de la Femme')
ON CONFLICT (id) DO NOTHING;

-- 4. Congés payés approuvés d'août 2026
INSERT INTO demande (id, reference, employe_id, type_absence, date_debut, date_fin, duree, statut, justificatif_fourni, motif, date_creation, date_decision) VALUES
(1, 'DEM-2026-001', 3, 'CONGE_PAYE', '2026-08-10', '2026-08-14', 5.00, 'APPROUVEE', FALSE, 'Congé été 2026', '2026-07-01 10:00:00', '2026-07-05 14:00:00'),
(2, 'DEM-2026-002', 5, 'CONGE_PAYE', '2026-08-17', '2026-08-21', 5.00, 'APPROUVEE', FALSE, 'Congé été 2026', '2026-07-02 11:00:00', '2026-07-06 09:30:00')
ON CONFLICT (id) DO NOTHING;

-- 5. Synchronisation des séquences auto-incrémentées PostgreSQL
SELECT setval(pg_get_serial_sequence('equipe', 'id'), COALESCE((SELECT MAX(id) FROM equipe), 1));
SELECT setval(pg_get_serial_sequence('employe', 'id'), COALESCE((SELECT MAX(id) FROM employe), 1));
SELECT setval(pg_get_serial_sequence('jour_ferie', 'id'), COALESCE((SELECT MAX(id) FROM jour_ferie), 1));
SELECT setval(pg_get_serial_sequence('demande', 'id'), COALESCE((SELECT MAX(id) FROM demande), 1));
