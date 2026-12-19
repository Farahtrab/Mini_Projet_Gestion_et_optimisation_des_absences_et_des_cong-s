-- Scénario 6, version PostgreSQL / Supabase : absences approuvées pendant les scénarios 2 à 4.
-- À exécuter dans Supabase -> SQL Editor, après data-scenario1-supabase.sql. Peut être relancé sans créer de doublon.
-- Résultat attendu pour juillet 2027 (équipe Support) : 8 jours de congé payé, 3 jours de maladie, taux 10 %.
BEGIN;

-- Soldes attendus au scénario 6 (Karim 15, Léa 6), modifiés uniquement si le congé n'est pas encore enregistré
UPDATE employe SET solde_conge = 15.00
WHERE matricule = 'EMP-003' AND NOT EXISTS (SELECT 1 FROM demande WHERE reference = 'DEM-2027-S3-1');
UPDATE employe SET solde_conge = 6.00
WHERE matricule = 'EMP-002' AND NOT EXISTS (SELECT 1 FROM demande WHERE reference = 'DEM-2027-S2-1');

INSERT INTO demande (reference, employe_id, type_absence, date_debut, date_fin, duree, statut,
                     justificatif_fourni, reference_justificatif, motif, date_creation, date_decision)
SELECT s.reference, e.id, s.type_absence, s.debut, s.fin, s.duree, 'APPROUVEE',
       s.justificatif IS NOT NULL, s.justificatif, s.motif, s.depot, s.decision
FROM (VALUES
    -- Léa : 9 au 13 août, 4 jours ouvrés (le 13 est férié)
    ('DEM-2027-S2-1', 'EMP-002', 'CONGE_PAYE', DATE '2027-08-09', DATE '2027-08-13', 4.00, NULL,
     'Congé été 2027', TIMESTAMP '2026-11-02 09:00:00', TIMESTAMP '2026-11-03 09:00:00'),
    -- Karim : 26 au 30 juillet, 5 jours ouvrés
    ('DEM-2027-S3-1', 'EMP-003', 'CONGE_PAYE', DATE '2027-07-26', DATE '2027-07-30', 5.00, NULL,
     'Congé été 2027', TIMESTAMP '2026-11-04 09:00:00', TIMESTAMP '2026-11-05 09:00:00'),
    -- Sonia : 28 juillet au 2 août, 4 jours ouvrés dont 3 en juillet
    ('DEM-2027-S3-2', 'EMP-004', 'CONGE_PAYE', DATE '2027-07-28', DATE '2027-08-02', 4.00, NULL,
     'Congé été 2027', TIMESTAMP '2026-11-06 09:00:00', TIMESTAMP '2026-11-07 09:00:00'),
    -- Paul : 5 au 7 juillet, 3 jours de maladie, solde inchangé
    ('DEM-2027-S4-1', 'EMP-005', 'MALADIE', DATE '2027-07-05', DATE '2027-07-07', 3.00, 'CERT-TEST-001',
     NULL, TIMESTAMP '2026-11-08 09:00:00', TIMESTAMP '2026-11-09 09:00:00')
) AS s(reference, matricule, type_absence, debut, fin, duree, justificatif, motif, depot, decision)
JOIN employe e ON e.matricule = s.matricule
ON CONFLICT (reference) DO NOTHING;

COMMIT;
