-- Scénario 5, version PostgreSQL / Supabase : quatre congés payés concurrents du 16 au 20 août 2027.
-- À exécuter dans Supabase -> SQL Editor, après data-scenario1-supabase.sql. Peut être relancé sans créer de doublon.
-- Ordre de dépôt : Paul, Karim, Léa, Sonia.
-- Résultat attendu : Sonia accordée (valeur 40), contre Paul par ordre d'arrivée (valeur 5).
INSERT INTO demande (reference, employe_id, type_absence, date_debut, date_fin, duree, statut,
                     justificatif_fourni, motif, date_creation)
SELECT s.reference, e.id, 'CONGE_PAYE', DATE '2027-08-16', DATE '2027-08-20', 5.00, 'EN_ATTENTE',
       FALSE, 'Congé été 2027', s.depot
FROM (VALUES
    ('DEM-2027-S5-1', 'EMP-005', TIMESTAMP '2026-12-01 09:00:00'),
    ('DEM-2027-S5-2', 'EMP-003', TIMESTAMP '2026-12-01 09:10:00'),
    ('DEM-2027-S5-3', 'EMP-002', TIMESTAMP '2026-12-01 09:20:00'),
    ('DEM-2027-S5-4', 'EMP-004', TIMESTAMP '2026-12-01 09:30:00')
) AS s(reference, matricule, depot)
JOIN employe e ON e.matricule = s.matricule
ON CONFLICT (reference) DO NOTHING;
