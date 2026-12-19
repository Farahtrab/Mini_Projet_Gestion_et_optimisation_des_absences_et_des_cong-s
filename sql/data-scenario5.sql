USE absences;

-- Scénario 5 : quatre congés payés concurrents, du lundi 16 au vendredi 20 août 2027 (5 jours ouvrés).
-- À exécuter après data-scenario1.sql. L'ordre de dépôt est Paul, Karim, Léa, Sonia.
-- Résultat attendu : Sonia accordée (valeur 40), contre Paul par ordre d'arrivée (valeur 5).
INSERT INTO demande (reference, employe_id, type_absence, date_debut, date_fin, duree, statut, justificatif_fourni, motif, date_creation)
SELECT s.reference, e.id, 'CONGE_PAYE', '2027-08-16', '2027-08-20', 5.00, 'EN_ATTENTE', FALSE, 'Congé été 2027', s.depot
FROM (
    SELECT 'DEM-2027-S5-1' AS reference, 'EMP-005' AS matricule, '2026-12-01 09:00:00' AS depot
    UNION ALL SELECT 'DEM-2027-S5-2', 'EMP-003', '2026-12-01 09:10:00'
    UNION ALL SELECT 'DEM-2027-S5-3', 'EMP-002', '2026-12-01 09:20:00'
    UNION ALL SELECT 'DEM-2027-S5-4', 'EMP-004', '2026-12-01 09:30:00'
) s
JOIN employe e ON e.matricule = s.matricule
WHERE NOT EXISTS (SELECT 1 FROM demande d WHERE d.reference = s.reference);
