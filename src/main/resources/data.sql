-- =====================================================================
-- Données initiales M2 (sprint 2) : scénario 1, mêmes valeurs que
-- sql/data-scenario1.sql du binôme B (équipes, employés, jours fériés).
-- Chaque bloc n'est inséré QUE si sa table est vide : une modification ou une
-- suppression faite par les RH n'est pas écrasée au redémarrage suivant.
-- =====================================================================

-- ---------- 1. Équipes ----------
-- Équipe Support : effectif minimal = 4
SET @init_equipes = (SELECT COUNT(*) = 0 FROM equipe);

INSERT INTO equipe (id, nom, effectif_minimal)
SELECT v.id, v.nom, v.effectif_minimal
FROM (
          SELECT 1 AS id, 'Support' AS nom, 4 AS effectif_minimal
    UNION ALL SELECT 2, 'Ressources Humaines', 1
) AS v
WHERE @init_equipes;

-- ---------- 2. Employés ----------
-- Nadia (Manager, solde 18j, ancienneté 8 ans) ; Léa (10j, 2 ans) ; Karim (20j, 6 ans)
-- Sonia (12j, 3 ans) ; Paul (5j, 1 an) ; Omar (RH)
SET @init_employes = (SELECT COUNT(*) = 0 FROM employe);

INSERT INTO employe (id, matricule, nom, prenom, email, date_embauche, solde_conge, actif, role, equipe_id)
SELECT v.id, v.matricule, v.nom, v.prenom, v.email, v.date_embauche, v.solde_conge, TRUE, v.role, v.equipe_id
FROM (
          SELECT 1 AS id, 'EMP-001' AS matricule, 'Ben Salem' AS nom, 'Nadia' AS prenom, 'nadia.manager@entreprise.tn' AS email, DATE '2019-01-15' AS date_embauche, 18.00 AS solde_conge, 'MANAGER' AS role, 1 AS equipe_id
    UNION ALL SELECT 2, 'EMP-002', 'Martin',   'Léa',   'lea.martin@entreprise.tn',     DATE '2025-01-15', 10.00, 'EMPLOYE', 1
    UNION ALL SELECT 3, 'EMP-003', 'Trabelsi', 'Karim', 'karim.trabelsi@entreprise.tn', DATE '2021-01-15', 20.00, 'EMPLOYE', 1
    UNION ALL SELECT 4, 'EMP-004', 'Dridi',    'Sonia', 'sonia.dridi@entreprise.tn',    DATE '2024-01-15', 12.00, 'EMPLOYE', 1
    UNION ALL SELECT 5, 'EMP-005', 'Dubois',   'Paul',  'paul.dubois@entreprise.tn',    DATE '2026-01-15',  5.00, 'EMPLOYE', 1
    UNION ALL SELECT 6, 'EMP-006', 'Gharbi',   'Omar',  'omar.rh@entreprise.tn',        DATE '2022-01-15', 25.00, 'RH', 2
) AS v
WHERE @init_employes;

-- ---------- 3. Jours fériés tunisiens 2027 ----------
SET @init_jours_feries = (SELECT COUNT(*) = 0 FROM jour_ferie);

INSERT INTO jour_ferie (id, date, libelle)
SELECT v.id, v.d, v.libelle
FROM (
          SELECT 1 AS id, DATE '2027-07-25' AS d, 'Fête de la République' AS libelle
    UNION ALL SELECT 2, DATE '2027-08-13', 'Fête de la Femme'
) AS v
WHERE @init_jours_feries;

-- ---------- 4. Congés payés approuvés d'août 2026 (Karim et Paul) ----------
SET @init_demandes = (SELECT COUNT(*) = 0 FROM demande);

INSERT INTO demande (id, reference, employe_id, type_absence, date_debut, date_fin, duree, statut, justificatif_fourni, motif, date_creation, date_decision)
SELECT v.id, v.reference, e.id, 'CONGE_PAYE', v.debut, v.fin, 5.00, 'APPROUVEE', FALSE, 'Congé été 2026', v.depot, v.decision
FROM (
          SELECT 1 AS id, 'DEM-2026-001' AS reference, 'EMP-003' AS matricule, DATE '2026-08-10' AS debut, DATE '2026-08-14' AS fin, TIMESTAMP '2026-07-01 10:00:00' AS depot, TIMESTAMP '2026-07-05 14:00:00' AS decision
    UNION ALL SELECT 2, 'DEM-2026-002', 'EMP-005', DATE '2026-08-17', DATE '2026-08-21', TIMESTAMP '2026-07-02 11:00:00', TIMESTAMP '2026-07-06 09:30:00'
) AS v
JOIN employe e ON e.matricule = v.matricule
WHERE @init_demandes;

-- ---------- 5. Comptes de test : mot de passe « password » pour tous (README) ----------
SET @init_comptes = (SELECT COUNT(*) = 0 FROM utilisateur);

INSERT INTO utilisateur (email, mot_de_passe_hash, role)
SELECT v.email, v.hash, v.role
FROM (
          SELECT 'omar.rh@entreprise.tn' AS email, '$2a$10$/PAOgi4xpZeGPJ4yOpEYJOfQNfuzl4whfvspUkSYyaKKKS4D1I78K' AS hash, 'RH' AS role
    UNION ALL SELECT 'nadia.manager@entreprise.tn', '$2a$10$b1pTJdZwpJzy/VXWArpeU.a262pVr8e4XBT1bN92xFMsYKAroTOVO', 'MANAGER'
    UNION ALL SELECT 'lea.martin@entreprise.tn', '$2a$10$8epSurUW7hgu6M/uvvmISuo.wf0GN7MTe5NZ/ndhommLFFwLTR6Ta', 'EMPLOYE'
    UNION ALL SELECT 'karim.trabelsi@entreprise.tn', '$2a$10$Unfw23HgCGVWKh1mRJq2ruBFxPMzAr8jWgO4Tv6AHulABNkcd0p7m', 'EMPLOYE'
    UNION ALL SELECT 'sonia.dridi@entreprise.tn', '$2a$10$FDs8iX/Bk2sGvyLYWTZAf.UnWEeTsVXvMUq8iI8iEcBu3deAlnume', 'EMPLOYE'
    UNION ALL SELECT 'paul.dubois@entreprise.tn', '$2a$10$Sk4TFoQymC8yzYduWOtY8OJM5YSRbsVlZlbw25Ngpu7bh.Yp59d5G', 'EMPLOYE'
) AS v
WHERE @init_comptes;
