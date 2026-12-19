USE absences;

-- 1. Équipes de l'entreprise
-- Équipe Support : effectif minimal = 4 
INSERT INTO equipe (id, nom, effectif_minimal) VALUES
(1, 'Support', 4),
(2, 'Ressources Humaines', 1)
ON DUPLICATE KEY UPDATE nom = VALUES(nom), effectif_minimal = VALUES(effectif_minimal);

-- 2. Employés
-- Nadia (Manager, solde 18j, ancienneté 8 ans)
-- Léa (solde 10j, ancienneté 2 ans)
-- Karim (solde 20j, ancienneté 6 ans)
-- Sonia (solde 12j, ancienneté 3 ans)
-- Paul (solde 5j, ancienneté 1 an)
-- Omar (RH)
INSERT INTO employe (id, matricule, nom, prenom, email, date_embauche, solde_conge, actif, equipe_id) VALUES
(1, 'EMP-001', 'Ben Salem', 'Nadia', 'nadia.manager@entreprise.tn', '2019-01-15', 18.00, TRUE, 1),
(2, 'EMP-002', 'Martin', 'Léa', 'lea.martin@entreprise.tn', '2025-01-15', 10.00, TRUE, 1),
(3, 'EMP-003', 'Trabelsi', 'Karim', 'karim.trabelsi@entreprise.tn', '2021-01-15', 20.00, TRUE, 1),
(4, 'EMP-004', 'Dridi', 'Sonia', 'sonia.dridi@entreprise.tn', '2024-01-15', 12.00, TRUE, 1),
(5, 'EMP-005', 'Dubois', 'Paul', 'paul.dubois@entreprise.tn', '2026-01-15', 5.00, TRUE, 1),
(6, 'EMP-006', 'Gharbi', 'Omar', 'omar.rh@entreprise.tn', '2022-01-15', 25.00, TRUE, 2)
ON DUPLICATE KEY UPDATE 
    nom = VALUES(nom), prenom = VALUES(prenom), email = VALUES(email),
    date_embauche = VALUES(date_embauche), solde_conge = VALUES(solde_conge), equipe_id = VALUES(equipe_id);

-- Rôles : Nadia est manager du Support, Omar est RH (colonne ajoutée par schema.sql)
UPDATE employe SET role = 'MANAGER' WHERE matricule = 'EMP-001';
UPDATE employe SET role = 'RH' WHERE matricule = 'EMP-006';

-- 3. Jours fériés tunisiens de l'année 2027 (Scénario 1)
INSERT INTO jour_ferie (id, date, libelle) VALUES
(1, '2027-07-25', 'Fête de la République'),
(2, '2027-08-13', 'Fête de la Femme')
ON DUPLICATE KEY UPDATE libelle = VALUES(libelle);

-- 4. Congés payés approuvés d'août 2026 
-- Karim : du lundi 10 au vendredi 14 août 2026 (5 jours ouvrés)
-- Paul : du lundi 17 au vendredi 21 août 2026 (5 jours ouvrés)
INSERT INTO demande (id, reference, employe_id, type_absence, date_debut, date_fin, duree, statut, justificatif_fourni, motif, date_creation, date_decision) VALUES
(1, 'DEM-2026-001', 3, 'CONGE_PAYE', '2026-08-10', '2026-08-14', 5.00, 'APPROUVEE', FALSE, 'Congé été 2026', '2026-07-01 10:00:00', '2026-07-05 14:00:00'),
(2, 'DEM-2026-002', 5, 'CONGE_PAYE', '2026-08-17', '2026-08-21', 5.00, 'APPROUVEE', FALSE, 'Congé été 2026', '2026-07-02 11:00:00', '2026-07-06 09:30:00')
ON DUPLICATE KEY UPDATE statut = VALUES(statut);

-- 5. Comptes de test : mot de passe « password » pour tous (README)
INSERT INTO utilisateur (email, mot_de_passe_hash, role) VALUES
('omar.rh@entreprise.tn', '$2a$10$/PAOgi4xpZeGPJ4yOpEYJOfQNfuzl4whfvspUkSYyaKKKS4D1I78K', 'RH'),
('nadia.manager@entreprise.tn', '$2a$10$b1pTJdZwpJzy/VXWArpeU.a262pVr8e4XBT1bN92xFMsYKAroTOVO', 'MANAGER'),
('lea.martin@entreprise.tn', '$2a$10$8epSurUW7hgu6M/uvvmISuo.wf0GN7MTe5NZ/ndhommLFFwLTR6Ta', 'EMPLOYE'),
('karim.trabelsi@entreprise.tn', '$2a$10$Unfw23HgCGVWKh1mRJq2ruBFxPMzAr8jWgO4Tv6AHulABNkcd0p7m', 'EMPLOYE'),
('sonia.dridi@entreprise.tn', '$2a$10$FDs8iX/Bk2sGvyLYWTZAf.UnWEeTsVXvMUq8iI8iEcBu3deAlnume', 'EMPLOYE'),
('paul.dubois@entreprise.tn', '$2a$10$Sk4TFoQymC8yzYduWOtY8OJM5YSRbsVlZlbw25Ngpu7bh.Yp59d5G', 'EMPLOYE')
ON DUPLICATE KEY UPDATE role = VALUES(role);
