// Données réelles (API Java), au même format que la démonstration de store.js :
// les fonctions de core.js s'appliquent donc aux deux.
import { store } from './store.js'
import { alertBox, card, esc } from './ui.js'

export const API_TYPE = { paid: 'CONGE_PAYE', unpaid: 'CONGE_SANS_SOLDE', sick: 'MALADIE', birth: 'CONGE_NAISSANCE', death: 'CONGE_DECES' }
const TYPE = { ...Object.fromEntries(Object.entries(API_TYPE).map(([type, api]) => [api, type])), ABSENT: 'absent' }
const STATUT = { EN_ATTENTE: 'pending', APPROUVEE: 'approved', REFUSEE: 'rejected', ANNULEE: 'cancelled' }
const ROLE = { EMPLOYE: 'employee', MANAGER: 'manager', RH: 'hr' }

let etat = { meId: null, db: null, me: null, erreur: '' }

const rafraichir = () => window.dispatchEvent(new Event('app:render'))

function convertir(donnees) {
  return {
    teams: donnees.equipes.map((equipe) => ({ id: String(equipe.id), name: equipe.nom, minStaff: equipe.effectifMinimal })),
    users: donnees.employes.map((employe) => ({ id: String(employe.id), name: `${employe.prenom} ${employe.nom}`, role: ROLE[employe.role], teamId: String(employe.equipeId), seniority: employe.anciennete, balance: employe.solde })),
    holidays: donnees.joursFeries.map((ferie) => ({ date: ferie.date, label: ferie.libelle })),
    reqs: donnees.absences.map((absence) => ({
      id: String(absence.id), userId: String(absence.employeId), type: TYPE[absence.type], status: STATUT[absence.statut],
      start: absence.dateDebut, end: absence.dateFin, days: absence.duree, createdAt: new Date(absence.dateCreation).getTime(),
      reason: absence.statut === 'REFUSEE' ? absence.commentaireDecision : '',
    })),
  }
}

async function charger(utilisateur) {
  const demande = { meId: utilisateur.id, db: null, me: null, erreur: '' }
  etat = demande
  try {
    const response = await fetch(`/api/planning/donnees?prenom=${encodeURIComponent(utilisateur.name)}`)
    if (!response.ok) throw new Error(response.status === 400 ? await response.text() : `HTTP ${response.status}`)
    const donnees = await response.json()
    demande.db = convertir(donnees)
    demande.me = demande.db.users.find((user) => user.id === String(donnees.utilisateurId))
  } catch (err) {
    console.error('Planning API error:', err)
    demande.erreur = `Impossible de charger les données depuis la base. ${err.message}`
  }
  if (etat === demande) rafraichir() // sinon, un autre chargement a été lancé entre-temps
}

/** Données de l'utilisateur connecté. Tant que `db` est null, la page affiche `attente`. */
export function lireBdd() {
  if (etat.meId !== store.meId) charger(store.me)
  return { db: etat.db, me: etat.me, attente: etat.erreur ? alertBox(esc(etat.erreur)) : card('<p class="text-sm text-muted">Chargement des données…</p>') }
}

export const demandeBdd = (id) => etat.db?.reqs.find((request) => request.id === id)

/** À appeler après une écriture en base : la page affichée relit les données. */
export function recharger() {
  etat = { meId: null, db: null, me: null, erreur: '' }
  rafraichir()
}

/** Envoie une écriture à l'API. Renvoie le message d'erreur du serveur, ou null si tout va bien. */
export async function ecrire(url, options) {
  try {
    const response = await fetch(url, options)
    if (response.ok) return null
    return (response.status === 400 && await response.text()) || `Erreur du serveur (HTTP ${response.status}).`
  } catch (err) {
    console.error('API error:', err)
    return 'Le serveur ne répond pas.'
  }
}

// Chaque changement de page relit la base (écouteur enregistré avant celui d'app.js)
addEventListener('hashchange', () => { etat = { meId: null, db: null, me: null, erreur: '' } })
