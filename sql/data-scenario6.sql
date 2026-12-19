USE absences;

-- Scénario 6 : absences approuvées pendant les scénarios 2 à 4, visibles dans le calendrier et les statistiques.
-- À exécuter après data-scenario1.sql. Peut être relancé sans créer de doublon.
-- Résultat attendu pour juillet 2027 (équipe Support) : 8 jours de congé payé, 3 jours de maladie, taux 10 %.
START TRANSACTION;

-- Soldes attendus au scénario 6 (Karim 15, Léa 6), modifiés uniquement si le congé n'est pas encore enregistré
UPDATE employe SET solde_conge = 15.00
WHERE matricule = 'EMP-003' AND NOT EXISTS (SELECT 1 FROM demande WHERE reference = 'DEM-2027-S3-1');
UPDATE employe SET solde_conge = 6.00
WHERE matricule = 'EMP-002' AND NOT EXISTS (SELECT 1 FROM demande WHERE reference = 'DEM-2027-S2-1');

INSERT INTO demande (reference, employe_id, type_absence, date_debut, date_fin, duree, statut,
                     justificatif_fourni, reference_justificatif, motif, date_creation, date_decision)
SELECT s.reference, e.id, s.type_absence, s.debut, s.fin, s.duree, 'APPROUVEE',
       s.justificatif IS NOT NULL, s.justificatif, s.motif, s.depot, s.decision
FROM (
    -- Léa : 9 au 13 août, 4 jours ouvrés (le 13 est férié)
    SELECT 'DEM-2027-S2-1' AS reference, 'EMP-002' AS matricule, 'CONGE_PAYE' AS type_absence,
           '2027-08-09' AS debut, '2027-08-13' AS fin, 4.00 AS duree, NULL AS justificatif,
           'Congé été 2027' AS motif, '2026-11-02 09:00:00' AS depot, '2026-11-03 09:00:00' AS decision
    -- Karim : 26 au 30 juillet, 5 jours ouvrés
    UNION ALL SELECT 'DEM-2027-S3-1', 'EMP-003', 'CONGE_PAYE', '2027-07-26', '2027-07-30', 5.00, NULL,
           'Congé été 2027', '2026-11-04 09:00:00', '2026-11-05 09:00:00'
    -- Sonia : 28 juillet au 2 août, 4 jours ouvrés dont 3 en juillet
    UNION ALL SELECT 'DEM-2027-S3-2', 'EMP-004', 'CONGE_PAYE', '2027-07-28', '2027-08-02', 4.00, NULL,
           'Congé été 2027', '2026-11-06 09:00:00', '2026-11-07 09:00:00'
    -- Paul : 5 au 7 juillet, 3 jours de maladie, solde inchangé
    UNION ALL SELECT 'DEM-2027-S4-1', 'EMP-005', 'MALADIE', '2027-07-05', '2027-07-07', 3.00, 'CERT-TEST-001',
           NULL, '2026-11-08 09:00:00', '2026-11-09 09:00:00'
) s
JOIN employe e ON e.matricule = s.matricule
WHERE NOT EXISTS (SELECT 1 FROM demande d WHERE d.reference = s.reference);

COMMIT;
