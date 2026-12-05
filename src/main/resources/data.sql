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
