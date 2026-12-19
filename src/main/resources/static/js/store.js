// Données affichées par les pages. Elles viennent de la base (GET /api/donnees-ecran), limitées à ce que le
// compte connecté a le droit de voir, et sont relues après chaque action et à chaque changement de page.
import { fmtRange } from './core.js'
import { TYPE_LIBELLE, api, invalider } from './serveur.js'

const ROLE = { EMPLOYE: 'employee', MANAGER: 'manager', RH: 'hr' }
const STATUT = { EN_ATTENTE: 'pending', APPROUVEE: 'approved', REFUSEE: 'rejected', ANNULEE: 'cancelled' }
export const TYPE_SERVEUR = { paid: 'CONGE_PAYE', unpaid: 'CONGE_SANS_SOLDE', sick: 'MALADIE', birth: 'CONGE_NAISSANCE', death: 'CONGE_DECES' }
// « ABSENT » : motif confidentiel masqué par le serveur (RG-04). Traité comme un type sensible, affiché « Absent ».
const TYPE = { ...Object.fromEntries(Object.entries(TYPE_SERVEUR).map(([local, serveur]) => [serveur, local])), ABSENT: 'sick' }
const VIDE = { users: [], teams: [], holidays: [], reqs: [], mails: [], conflictCount: 0 }

/** Appel de /api/demandes : les erreurs de règle de gestion y sont du texte simple, pas du JSON. */
async function appel(method, url, body) {
  const response = await fetch(url, {
    method,
    headers: body ? { 'Content-Type': 'application/json' } : {},
    body: body ? JSON.stringify(body) : undefined,
  }).catch(() => { throw new Error("Serveur injoignable : vérifiez que l'application est démarrée.") })
  if (response.ok) return
  const texte = await response.text()
  let message = texte
  try { message = JSON.parse(texte).message || `Erreur du serveur (code ${response.status}).` } catch { /* texte simple */ }
  throw new Error(message || `Erreur du serveur (code ${response.status}).`)
}

class AppStore {
  constructor() {
    this.db = VIDE
    this.meId = null
    this.listeners = new Set()
  }
  get me() { return this.db.users.find((user) => user.id === this.meId) || null }
  subscribe(listener) { this.listeners.add(listener); return () => this.listeners.delete(listener) }
  notify() { this.listeners.forEach((listener) => listener()) }

  async initSession() {
    const response = await fetch('/api/me', { redirect: 'manual', headers: { Accept: 'application/json' } })
    if (response.type === 'opaqueredirect' || response.status === 401 || response.status === 403) {
      location.href = '/login.html'
      return
    }
    if (!response.ok) throw new Error(`/api/me a répondu ${response.status}`)
    this.role = ROLE[(await response.json()).role] || 'employee'
    await this.actualiser()
  }

  /** Relit la base et redessine la page. */
  async actualiser() {
    const [donnees, notifications] = await Promise.all([
      api('GET', '/api/donnees-ecran'),
      api('GET', '/api/notifications').catch(() => []),
    ])
    const moi = String(donnees.moi)
    this.db = {
      users: donnees.employes.map((e) => ({
        id: String(e.id), name: e.nom, email: e.email, teamId: String(e.equipeId), seniority: e.anciennete,
        role: String(e.id) === moi ? this.role : ROLE[e.role] || 'employee', balance: Number(e.solde ?? 0),
      })),
      teams: donnees.equipes.map((e) => ({ id: String(e.id), name: e.nom, minStaff: e.effectifMinimal })),
      holidays: donnees.joursFeries.map((j) => ({ id: String(j.id), date: j.date, label: j.libelle })),
      reqs: donnees.demandes.map((d) => ({
        id: String(d.id), userId: String(d.employeId), type: TYPE[d.type], start: d.debut, end: d.fin,
        days: Number(d.duree), status: STATUT[d.statut], createdAt: new Date(d.depot).getTime(),
        proofRef: d.justificatif || undefined,
        reason: d.statut === 'REFUSEE' ? d.commentaire : undefined,
      })),
      mails: notifications.map((n) => ({
        id: `${n.nature}-${n.demandeId}`, at: n.date, toId: moi,
        subject: n.nature === 'A_VALIDER' ? `Nouvelle demande de ${n.employeNom}` : n.statut === 'APPROUVEE' ? 'Votre demande est approuvée' : 'Votre demande est refusée',
        body: `${TYPE_LIBELLE[n.type] || n.type} ${fmtRange(n.dateDebut, n.dateFin)}${n.motif && n.statut === 'REFUSEE' ? `\nMotif : ${n.motif}` : ''}`,
      })),
      conflictCount: donnees.conflits,
    }
    this.meId = moi
    invalider('/api/')
    this.notify()
  }

  logout() { this.meId = null; location.href = '/logout' }

  /** Dépose une demande : les règles de gestion sont vérifiées par le serveur. */
  async submit(params) {
    try {
      await appel('POST', `/api/demandes${params.historical ? '?historique=true' : ''}`, {
        employe: { id: Number(params.userId) },
        type: TYPE_SERVEUR[params.type],
        dateDebut: params.start,
        dateFin: params.end,
        justificatifFourni: Boolean(params.proof),
        referenceJustificatif: params.proof ? params.proofRef.trim() : null,
      })
    } catch (erreur) {
      return { ok: false, errors: [erreur.message] }
    }
    await this.actualiser()
    return { ok: true, errors: [] }
  }

  /** Annule une demande ; le serveur recrédite le solde si elle était approuvée (RG-06). */
  async cancel(id) {
    await appel('PATCH', `/api/demandes/${id}/annuler`)
    await this.actualiser()
  }
}

export const store = new AppStore()
