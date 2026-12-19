# Scénarios de test

Les 7 scénarios se jouent **dans l'ordre**, sur les **mêmes données**. Dates en 2027. Les contrôles de délai se font par rapport à la date du jour du test.

Colonne **Statut** : à remplir pendant les tests (OK / KO + lien vers la capture ou l'issue).

## Données de départ communes (scénario 1)

| Nom | Rôle | Solde CP | Ancienneté |
|---|---|---|---|
| Omar | RH | - | - |
| Nadia | Manager | 18 | 8 ans |
| Léa | Employé | 10 | 2 ans |
| Karim | Employé | 20 | 6 ans |
| Sonia | Employé | 12 | 3 ans |
| Paul | Employé | 5 | 1 an |

- Équipe **Support**, effectif minimal **4**.
- Jours fériés : 25 juillet 2027 (Fête de la République), 13 août 2027 (Fête de la Femme).
- Congés payés approuvés d'août 2026 : Karim (10 au 14 août), Paul (17 au 21 août).

---

## Scénario 1 : Gestion des entités

| Données de départ | Étapes | Résultat attendu | Statut |
|---|---|---|---|
| Base vide | 1. Créer l'équipe Support (min. 4), le compte RH d'Omar et les 5 employés avec solde et ancienneté. | Tout est enregistré. | |
| | 2. Saisir les jours fériés du 25/07/2027 et du 13/08/2027. | Les 2 jours fériés existent. | |
| | 3. Saisir les congés payés approuvés d'août 2026 de Karim (10 au 14) et de Paul (17 au 21). | Les 2 congés sont enregistrés. | |
| | 4. Modifier le solde de Léa, puis le remettre à 10. Supprimer un jour férié ajouté par erreur. | Modification et suppression enregistrées. | |
| | 5. Se connecter avec chaque rôle. En tant que Léa, ouvrir directement un écran manager ou RH. | Chaque rôle ne voit que ses écrans ; Léa voit « accès refusé ». | |
| | 6. Regarder la table des utilisateurs dans MySQL. | Aucun mot de passe lisible (code illisible BCrypt). | |

## Scénario 2 : Création et validation d'une demande

| Données de départ | Étapes | Résultat attendu | Statut |
|---|---|---|---|
| Fin du scénario 1 (solde Léa 10) | 1. Léa dépose un CP du lun. 9 au ven. 13 août 2027. | Durée = **4 jours** (le 13 août est férié). | |
| | 2. Vérifier MailHog. | Nadia reçoit un mail à l'arrivée de la demande. | |
| | 3. Karim dépose un CP du ven. 6 au mar. 10 août 2027, consulte la durée, puis annule. | Durée = **3 jours** (week-end exclu) ; statut « annulée ». | |
| | 4. Nadia approuve la demande de Léa. | Léa reçoit un mail ; solde de Léa **10 → 6**. | |
| | 5. Vérifier le solde de Karim. | La demande annulée ne décompte rien (20 jours). | |

## Scénario 3 : Détection des conflits

| Données de départ | Étapes | Résultat attendu | Statut |
|---|---|---|---|
| Fin du scénario 2 | 1. Paul (solde 5) demande un CP du lun. 9 au ven. 20 août 2027. | Refusée : **5 jours disponibles, 9 demandés**. | |
| | 2. Léa demande un CP du jeu. 12 au lun. 16 août 2027. | Refusée : **chevauchement** avec sa demande du 9 au 13 août. | |
| | 3. Karim dépose un CP du lun. 26 au ven. 30 juillet 2027 ; Nadia l'approuve. | Approuvée. | |
| | 4. Sonia demande un CP du mer. 28 juillet au lun. 2 août 2027. | Alerte à Nadia sur les **28, 29 et 30 juillet** (3 présents sur 4 requis), **pas** sur le 2 août. | |
| | 5. Nadia confirme. | La demande de Sonia (**4 jours**) est approuvée. | |

## Scénario 4 : Règles de gestion

| Données de départ | Étapes | Résultat attendu | Statut |
|---|---|---|---|
| Fin du scénario 3 | 1. Léa demande un CP qui commence dans 3 jours. | Refusée : **délai de 7 jours** non respecté. | |
| | 2. Paul déclare une maladie du lun. 5 au mer. 7 juillet 2027 **sans** justificatif. | Refusée : justificatif manquant. | |
| | 3. Paul refait la demande avec « justificatif fourni » et une référence. | Acceptée, sans délai (même si déjà commencée) ; solde de Paul **inchangé (5)**. | |
| | 4. Un collègue consulte le calendrier. | Il voit « absent » sans motif ; la référence n'est visible que du manager et des RH. | |
| | 5. Nadia dépose un CP le lun. 20 septembre 2027 et tente de l'approuver elle-même. | Impossible ; la demande est traitée par **Omar** (RH). | |
| | 6. Karim déclare un congé de naissance le lun. 6 septembre 2027 : sans justificatif, puis avec la référence. | Refusé sans justificatif, accepté avec ; solde non décompté. | |
| | 7. Léa déclare un congé de décès le mar. 7 septembre 2027 : sans justificatif, puis avec la référence. | Refusé sans justificatif, accepté avec ; solde non décompté. | |
| | 8. Vérifier la visibilité de la référence. | Consultable seulement par le manager de l'équipe et les RH. | |

## Scénario 5 : Optimisation automatique des demandes concurrentes

| Données de départ | Étapes | Résultat attendu | Statut |
|---|---|---|---|
| Fin du scénario 4 | 1. Paul, Karim, Léa, Sonia déposent, **dans cet ordre**, un CP du lun. 16 au ven. 20 août 2027 (5 jours ouvrés). | 4 demandes concurrentes. | ✅ Demandes chargées par `sql/data-scenario5.sql` (pas par le formulaire) |
| | 2. Nadia lance l'optimisation sur cette semaine, puis valide la proposition. | **Seule la demande de Sonia est accordée** : score 5×1+3 = 8, valeur 8×5 = **40**. | ✅ Testé (JUnit `ScenariosOptimisationTest`) et rejoué par l'API le 19/12/2026 : Sonia 8, valeur 40 |
| | 3. Vérifier les refus. | Léa (score 7), Karim (score 6), Paul (score 1) refusés. | ✅ Testé (JUnit `ScenariosOptimisationTest`) et rejoué par l'API le 19/12/2026 : 7, 6, 1 |
| | 4. Vérifier l'effectif minimal. | Jamais violé. | ✅ Testé (JUnit `ScenariosOptimisationTest`) et rejoué par l'API le 19/12/2026 : 1 seul absent sur 5, 4 présents |
| | 5. Regarder la comparaison. | Ordre d'arrivée : seule la demande de Paul est accordée, valeur 1×5 = **5**. | ✅ Testé (JUnit `ScenariosOptimisationTest`) et rejoué par l'API le 19/12/2026 : Paul seul, valeur 5 |

## Scénario 6 : Visualisation et statistiques

| Données de départ | Étapes | Résultat attendu | Statut |
|---|---|---|---|
| Fin du scénario 5 | 1. Consulter le calendrier de l'équipe Support pour juillet et août 2027. | Chaque absence affiche employé, dates, type et statut ; jours fériés signalés. | ✅ OK, rejoué par l'API le 19/12/2026 (`/api/calendar/events`), après `sql/data-scenario6.sql` |
| | 2. Consulter les tableaux de bord pour juillet 2027. | **8 jours de CP** approuvés (Karim 5, Sonia 3). | ✅ OK, rejoué par l'API le 19/12/2026 : 8 jours |
| | | **3 jours de maladie** (Paul). | ✅ OK : 3 jours |
| | | Taux d'absence de l'équipe **10 %** (11 jours sur 5 employés × 22 jours ouvrés = 110). | ✅ OK : 10 % (11 / 110) |
| | | Soldes de CP : **Karim 15**, **Léa 6**. | ✅ OK : Karim 15, Léa 6 |

## Scénario 7 : Mise à jour et ré-optimisation

| Données de départ | Étapes | Résultat attendu | Statut |
|---|---|---|---|
| Fin du scénario 6 | 1. Léa annule sa demande approuvée du 9 au 13 août. | Solde de Léa **6 → 10** ; statut « annulée » ; disparaît du calendrier actif ; Nadia reçoit un mail. | ✅ OK, rejoué par l'API le 19/12/2026 : solde 10, statut « annulée », retirée du calendrier, mail d'annulation envoyé à Nadia (vérifié avec un serveur SMTP de test, pas encore avec MailHog) |
| | 2. Karim dépose un CP du lun. 23 au ven. 27 août 2027. | Demande enregistrée. | ✅ OK, rejoué par l'API le 19/12/2026 (5 jours calculés) |
| | 3. Nadia relance l'optimisation sur la semaine du 23 au 27 août. | Planification recalculée **uniquement** pour cette semaine ; demande de Karim **accordée** (aucun conflit) ; calendrier mis à jour. | ✅ Testé (JUnit `ScenariosOptimisationTest`) et rejoué par l'API le 19/12/2026 : Karim 6, valeur 30, calendrier à jour |
