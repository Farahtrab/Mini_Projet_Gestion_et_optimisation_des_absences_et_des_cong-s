-- Données du scénario 1 pour PostgreSQL / Supabase
-- Lancé au démarrage uniquement avec le profil supabase ET DEMO_SEED=true.
-- Chaque table n'est remplie que si elle est vide : rien n'est modifié ni effacé.

-- 1. Équipes
INSERT INTO equipe (id, nom, effectif_minimal)
SELECT v.id, v.nom, v.effectif_minimal
FROM (VALUES
(1, 'Support', 4),
(2, 'Ressources Humaines', 1)
) AS v(id, nom, effectif_minimal)
WHERE NOT EXISTS (SELECT 1 FROM equipe);

-- 2. Employés (avec leur rôle)
INSERT INTO employe (id, matricule, nom, prenom, email, date_embauche, solde_conge, actif, equipe_id, role)
SELECT v.id, v.matricule, v.nom, v.prenom, v.email, v.date_embauche, v.solde_conge, TRUE, v.equipe_id, v.role
FROM (VALUES
(1, 'EMP-001', 'Ben Salem', 'Nadia', 'nadia.manager@entreprise.tn', DATE '2019-01-15', 18.00, 1, 'MANAGER'),
(2, 'EMP-002', 'Martin', 'Léa', 'lea.martin@entreprise.tn', DATE '2025-01-15', 10.00, 1, 'EMPLOYE'),
(3, 'EMP-003', 'Trabelsi', 'Karim', 'karim.trabelsi@entreprise.tn', DATE '2021-01-15', 20.00, 1, 'EMPLOYE'),
(4, 'EMP-004', 'Dridi', 'Sonia', 'sonia.dridi@entreprise.tn', DATE '2024-01-15', 12.00, 1, 'EMPLOYE'),
(5, 'EMP-005', 'Dubois', 'Paul', 'paul.dubois@entreprise.tn', DATE '2026-01-15', 5.00, 1, 'EMPLOYE'),
(6, 'EMP-006', 'Gharbi', 'Omar', 'omar.rh@entreprise.tn', DATE '2022-01-15', 25.00, 2, 'RH')
) AS v(id, matricule, nom, prenom, email, date_embauche, solde_conge, equipe_id, role)
WHERE NOT EXISTS (SELECT 1 FROM employe);

-- 3. Jours fériés tunisiens de l'année 2027
INSERT INTO jour_ferie (id, date, libelle)
SELECT v.id, v.d, v.libelle
FROM (VALUES
(1, DATE '2027-07-25', 'Fête de la République'),
(2, DATE '2027-08-13', 'Fête de la Femme')
) AS v(id, d, libelle)
WHERE NOT EXISTS (SELECT 1 FROM jour_ferie);

-- 4. Congés payés approuvés d'août 2026 (Karim et Paul)
INSERT INTO demande (id, reference, employe_id, type_absence, date_debut, date_fin, duree, statut, justificatif_fourni, motif, date_creation, date_decision)
SELECT v.id, v.reference, e.id, 'CONGE_PAYE', v.debut, v.fin, 5.00, 'APPROUVEE', FALSE, 'Congé été 2026', v.depot, v.decision
FROM (VALUES
(1, 'DEM-2026-001', 'EMP-003', DATE '2026-08-10', DATE '2026-08-14', TIMESTAMP '2026-07-01 10:00:00', TIMESTAMP '2026-07-05 14:00:00'),
(2, 'DEM-2026-002', 'EMP-005', DATE '2026-08-17', DATE '2026-08-21', TIMESTAMP '2026-07-02 11:00:00', TIMESTAMP '2026-07-06 09:30:00')
) AS v(id, reference, matricule, debut, fin, depot, decision)
JOIN employe e ON e.matricule = v.matricule
WHERE NOT EXISTS (SELECT 1 FROM demande);

-- 5. Comptes de test (mot de passe commun dans le README, haché avec BCrypt)
INSERT INTO utilisateur (email, mot_de_passe_hash, role)
SELECT v.email, v.hash, v.role
FROM (VALUES
('omar.rh@entreprise.tn', '$2a$10$/PAOgi4xpZeGPJ4yOpEYJOfQNfuzl4whfvspUkSYyaKKKS4D1I78K', 'RH'),
('nadia.manager@entreprise.tn', '$2a$10$b1pTJdZwpJzy/VXWArpeU.a262pVr8e4XBT1bN92xFMsYKAroTOVO', 'MANAGER'),
('lea.martin@entreprise.tn', '$2a$10$8epSurUW7hgu6M/uvvmISuo.wf0GN7MTe5NZ/ndhommLFFwLTR6Ta', 'EMPLOYE'),
('karim.trabelsi@entreprise.tn', '$2a$10$Unfw23HgCGVWKh1mRJq2ruBFxPMzAr8jWgO4Tv6AHulABNkcd0p7m', 'EMPLOYE'),
('sonia.dridi@entreprise.tn', '$2a$10$FDs8iX/Bk2sGvyLYWTZAf.UnWEeTsVXvMUq8iI8iEcBu3deAlnume', 'EMPLOYE'),
('paul.dubois@entreprise.tn', '$2a$10$Sk4TFoQymC8yzYduWOtY8OJM5YSRbsVlZlbw25Ngpu7bh.Yp59d5G', 'EMPLOYE')
) AS v(email, hash, role)
WHERE NOT EXISTS (SELECT 1 FROM utilisateur);

-- 6. Synchronisation des séquences (les lignes ci-dessus fixent leurs identifiants), jamais en arrière
SELECT setval(pg_get_serial_sequence('equipe', 'id'), GREATEST((SELECT MAX(id) FROM equipe), (SELECT last_value FROM equipe_id_seq)));
SELECT setval(pg_get_serial_sequence('employe', 'id'), GREATEST((SELECT MAX(id) FROM employe), (SELECT last_value FROM employe_id_seq)));
SELECT setval(pg_get_serial_sequence('jour_ferie', 'id'), GREATEST((SELECT MAX(id) FROM jour_ferie), (SELECT last_value FROM jour_ferie_id_seq)));
SELECT setval(pg_get_serial_sequence('demande', 'id'), GREATEST((SELECT MAX(id) FROM demande), (SELECT last_value FROM demande_id_seq)));
