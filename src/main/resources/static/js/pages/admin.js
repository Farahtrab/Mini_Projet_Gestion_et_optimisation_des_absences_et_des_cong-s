import { dow, fmt, fmtTime } from '../core.js'
import { store } from '../store.js'
import { alertBox, avatar, badge, button, card, esc, field, input, option, pageHeader, select, table, td } from '../ui.js'
import { api, confirmer, etatChargement, invalider, jours, lire, ouvrirFormulaire, redessiner } from '../serveur.js'

// Pages Employés, Équipes, Jours fériés et Journal des actions (M2) : maquette du binôme B
// branchée sur les API REST (/api/employes, /api/equipes, /api/jours-feries, /api/journal).

const API = { equipes: '/api/equipes', employes: '/api/employes', joursFeries: '/api/jours-feries', journal: '/api/journal' }
const adminState = {
  equipe: '',
  holidayYear: String(new Date().getFullYear()),
  journalEmploye: '',
}

const aujourdhui = () => new Date().toISOString().slice(0, 10)
const nombre = (value) => (value === null || value === '' ? null : Number(value))
const ans = (n) => `${n} an${n > 1 ? 's' : ''}`
const nomComplet = (e) => `${e.prenom} ${e.nom}`
const ROLES = { EMPLOYE: 'Employé', MANAGER: 'Manager', RH: 'Ressources humaines' }
const badgeRole = (role) => badge(ROLES[role] || role, role === 'RH' ? 'blue' : role === 'MANAGER' ? 'brand' : 'slate')
const boutonsLigne = (attr, id, nom) => `<div class="flex justify-end gap-1">${button('', { variant: 'ghost', size: 'sm', attrs: `data-edit-${attr}="${id}" aria-label="Modifier ${esc(nom)}"`, iconName: 'edit' })}${button('', { variant: 'ghost', size: 'sm', attrs: `data-delete-${attr}="${id}" aria-label="Supprimer ${esc(nom)}"`, iconName: 'trash' })}</div>`

/* ---------------------------------------------------------------- Employés */

export function employeesPage() {
  const employes = lire(API.employes)
  const equipes = lire(API.equipes)
  const attente = etatChargement(employes, equipes)
  const filtre = option('', 'Toutes les équipes', !adminState.equipe) + (equipes.data || []).map((e) => option(e.id, e.nom, String(e.id) === adminState.equipe)).join('')
  const entete = pageHeader('Employés', 'Matricule, coordonnées, équipe, solde de congé payé et ancienneté.', `${select(filtre, 'name="equipe" aria-label="Filtrer par équipe"')}${button('Ajouter un employé', { attrs: `data-add-user ${equipes.data?.length ? '' : 'disabled'}`, iconName: 'plus' })}`)
  if (attente) return { html: `${entete}${card(attente)}` }
  const liste = employes.data.filter((e) => !adminState.equipe || e.equipeId === Number(adminState.equipe))
  const rows = liste.map((e) => `<tr class="hover:bg-slate-50/70">${td(esc(e.matricule), 'whitespace-nowrap font-mono text-xs text-muted')}${td(`<span class="flex items-center gap-2 font-medium">${avatar(e.prenom, 26)}${esc(nomComplet(e))}</span>`)}${td(esc(e.email), 'text-muted')}${td(badgeRole(e.role))}${td(esc(e.equipeNom || '—'))}${td(jours(e.soldeConge), 'whitespace-nowrap')}${td(`<span title="Embauché le ${esc(fmt(e.dateEmbauche))}">${ans(e.anciennete)}</span>`, 'whitespace-nowrap')}${td(e.actif ? badge('Actif', 'green') : badge('Inactif'))}${td(boutonsLigne('user', e.id, nomComplet(e)))}</tr>`).join('')
  return {
    html: `${entete}${equipes.data.length ? '' : `<div class="mb-4">${alertBox("Créez d'abord une équipe : chaque employé doit appartenir à une équipe.", 'amber')}</div>`}${card(table(['Matricule', 'Nom', 'E-mail', 'Rôle', 'Équipe', 'Solde', 'Ancienneté', 'Statut', ''], rows, adminState.equipe ? 'Aucun employé dans cette équipe.' : 'Aucun employé pour le moment.'), '', false)}<p class="mt-3 flex items-center gap-2 text-xs text-muted">L'ancienneté est calculée depuis la date d'embauche.</p>`,
    mount(root) {
      root.querySelector('[name=equipe]').addEventListener('change', (event) => { adminState.equipe = event.target.value; redessiner() })
      root.querySelector('[data-add-user]').addEventListener('click', () => openUserForm({ role: 'EMPLOYE', soldeConge: 0, actif: true, dateEmbauche: aujourdhui(), equipeId: Number(adminState.equipe) || equipes.data[0]?.id }, equipes.data))
      root.querySelectorAll('[data-edit-user]').forEach((node) => node.addEventListener('click', () => openUserForm(employes.data.find((e) => e.id === Number(node.dataset.editUser)), equipes.data)))
      root.querySelectorAll('[data-delete-user]').forEach((node) => node.addEventListener('click', () => {
        const e = employes.data.find((item) => item.id === Number(node.dataset.deleteUser))
        confirmer({
          titre: "Supprimer l'employé",
          message: `<p>Supprimer <b>${esc(nomComplet(e))}</b> (${esc(e.matricule)}, ${esc(e.email)}) ?</p><p class="mt-2 text-xs text-muted">Cette action est définitive.</p>`,
          bouton: button('Supprimer', { variant: 'danger', attrs: 'data-confirm' }),
          envoyer: () => api('DELETE', `${API.employes}/${e.id}`),
          succes: 'Employé supprimé',
          apres: () => invalider(API.employes, API.equipes),
        })
      }))
    },
  }
}

function openUserForm(employe, equipes) {
  const isEdit = Boolean(employe.id)
  const teamOptions = equipes.map((team) => option(team.id, team.nom, employe.equipeId === team.id)).join('')
  ouvrirFormulaire({
    titre: isEdit ? "Modifier l'employé" : 'Nouvel employé',
    corps: `${field('Matricule', input(`name="matricule" required maxlength="30" value="${esc(employe.matricule || '')}" placeholder="Ex. : EMP-007"`))}<div class="grid grid-cols-2 gap-4">${field('Prénom', input(`name="prenom" required maxlength="100" value="${esc(employe.prenom || '')}"`))}${field('Nom', input(`name="nom" required maxlength="100" value="${esc(employe.nom || '')}"`))}</div>${field('E-mail', input(`name="email" type="email" required maxlength="150" value="${esc(employe.email || '')}"`))}<div class="grid grid-cols-2 gap-4">${field('Rôle', select(Object.entries(ROLES).map(([value, label]) => option(value, label, (employe.role || 'EMPLOYE') === value)).join(''), 'name="role"'))}${field('Équipe', select(teamOptions, 'name="equipeId" required'))}</div><div class="grid grid-cols-2 gap-4">${field('Solde de congé payé (j)', input(`name="soldeConge" type="number" min="0" step="0.5" required value="${employe.soldeConge ?? 0}"`))}${field("Date d'embauche", input(`name="dateEmbauche" type="date" required max="${aujourdhui()}" value="${esc(employe.dateEmbauche || '')}"`), "L'ancienneté en est déduite.")}</div><label class="flex cursor-pointer items-center gap-2 text-sm"><input type="checkbox" name="actif" class="size-4 accent-brand-700" ${employe.actif === false ? '' : 'checked'}> Employé actif</label>`,
    envoyer: (data) => {
      const corps = {
        matricule: data.get('matricule'),
        prenom: data.get('prenom'),
        nom: data.get('nom'),
        email: data.get('email'),
        equipeId: nombre(data.get('equipeId')),
        soldeConge: nombre(data.get('soldeConge')),
        dateEmbauche: data.get('dateEmbauche') || null,
        actif: data.get('actif') === 'on',
        role: data.get('role'),
      }
      return isEdit ? api('PUT', `${API.employes}/${employe.id}`, corps) : api('POST', API.employes, corps)
    },
    succes: isEdit ? 'Employé modifié' : 'Employé créé',
    apres: () => invalider(API.employes, API.equipes),
  })
}

/* ---------------------------------------------------------------- Équipes */

export function teamsPage() {
  const equipes = lire(API.equipes)
  const employes = lire(API.employes)
  const entete = pageHeader('Équipes', "Définissez l'effectif minimal à garantir chaque jour ouvré.", button('Ajouter une équipe', { attrs: 'data-add-team', iconName: 'plus' }))
  const attente = etatChargement(equipes, employes)
  if (attente) return { html: `${entete}${card(attente)}` }
  const membres = (team) => employes.data.filter((e) => e.equipeId === team.id)
  const cards = equipes.data.map((team) => card(`<div class="flex items-start justify-between"><div><h2 class="text-lg font-bold">${esc(team.nom)}</h2><p class="text-sm text-muted">Manager : ${esc(membres(team).filter((e) => e.role === 'MANAGER').map(nomComplet).join(', ') || 'non défini')}</p>${team.nombreEmployes < team.effectifMinimal ? `<p class="mt-1">${badge("Sous l'effectif minimal", 'amber')}</p>` : ''}</div><div class="flex gap-1">${button('', { variant: 'ghost', size: 'sm', attrs: `data-edit-team="${team.id}" aria-label="Modifier"`, iconName: 'edit' })}${button('', { variant: 'ghost', size: 'sm', attrs: `data-delete-team="${team.id}" aria-label="Supprimer"`, iconName: 'trash' })}</div></div><div class="mt-4 grid grid-cols-2 gap-3"><div class="rounded-lg bg-slate-50 p-3"><p class="text-xs text-muted">Membres</p><p class="font-display text-2xl font-bold">${team.nombreEmployes}</p></div><div class="rounded-lg bg-brand-50 p-3"><p class="text-xs text-brand-800">Effectif minimal</p><p class="font-display text-2xl font-bold text-brand-800">${team.effectifMinimal}</p></div></div><div class="mt-4 flex -space-x-2">${membres(team).map((e) => `<span title="${esc(nomComplet(e))}" class="rounded-full ring-2 ring-white">${avatar(e.prenom, 30)}</span>`).join('')}</div>`)).join('')
  return {
    html: `${entete}${equipes.data.length ? `<div class="grid gap-4 md:grid-cols-2">${cards}</div>` : card('<p class="py-8 text-center text-sm text-muted">Aucune équipe pour le moment. Commencez par en ajouter une.</p>')}<p class="mt-3 text-xs text-muted">Une équipe ne peut être supprimée que lorsqu'elle ne contient plus aucun employé. Les membres se choisissent dans la fiche de chaque employé.</p>`,
    mount(root) {
      root.querySelector('[data-add-team]').addEventListener('click', () => openTeamForm({ effectifMinimal: 1 }))
      root.querySelectorAll('[data-edit-team]').forEach((node) => node.addEventListener('click', () => openTeamForm(equipes.data.find((team) => team.id === Number(node.dataset.editTeam)))))
      root.querySelectorAll('[data-delete-team]').forEach((node) => node.addEventListener('click', () => {
        const team = equipes.data.find((item) => item.id === Number(node.dataset.deleteTeam))
        confirmer({
          titre: "Supprimer l'équipe",
          message: `<p>Supprimer l'équipe <b>${esc(team.nom)}</b> ?</p><p class="mt-2 text-xs text-muted">Cette action est définitive.</p>`,
          bouton: button('Supprimer', { variant: 'danger', attrs: 'data-confirm' }),
          envoyer: () => api('DELETE', `${API.equipes}/${team.id}`),
          succes: 'Équipe supprimée',
          apres: () => invalider(API.equipes),
        })
      }))
    },
  }
}

function openTeamForm(team) {
  ouvrirFormulaire({
    titre: team.id ? "Modifier l'équipe" : 'Nouvelle équipe',
    corps: `${field("Nom de l'équipe", input(`name="nom" required maxlength="100" value="${esc(team.nom || '')}"`))}${field('Effectif minimal', input(`name="effectifMinimal" type="number" min="1" step="1" required value="${team.effectifMinimal ?? 1}"`), 'Nombre minimum de présents chaque jour ouvré.')}`,
    envoyer: (data) => {
      const corps = { nom: data.get('nom'), effectifMinimal: nombre(data.get('effectifMinimal')) }
      return team.id ? api('PUT', `${API.equipes}/${team.id}`, corps) : api('POST', API.equipes, corps)
    },
    succes: 'Équipe enregistrée',
    apres: () => invalider(API.equipes, API.employes),
  })
}

/* ---------------------------------------------------------------- Jours fériés */

export function holidaysPage() {
  const annee = new Date().getFullYear()
  const annees = [annee - 1, annee, annee + 1, annee + 2].map(String)
  const joursFeries = lire(`${API.joursFeries}?annee=${adminState.holidayYear}`)
  const entete = pageHeader('Jours fériés', 'Jours fériés tunisiens. Les fêtes religieuses dépendent du calendrier lunaire : à saisir chaque année.', `${select(annees.map((year) => option(year, year, adminState.holidayYear === year)).join(''), 'name="holidayYear"')}${button('Ajouter', { attrs: 'data-add-holiday', iconName: 'plus' })}`)
  const attente = etatChargement(joursFeries)
  const rows = attente ? '' : [...joursFeries.data].sort((a, b) => a.date.localeCompare(b.date)).map((holiday) => `<tr>${td(esc(fmt(holiday.date)), 'whitespace-nowrap font-medium')}${td(esc(holiday.libelle))}${td(dow(holiday.date) >= 5 ? badge('Week-end (sans effet)') : badge('Jour ouvré neutralisé', 'blue'))}${td(boutonsLigne('holiday', holiday.id, holiday.libelle))}</tr>`).join('')
  return {
    html: `${entete}${attente ? card(attente) : card(table(['Date', 'Intitulé', 'Effet', ''], rows, `Aucun jour férié saisi pour ${adminState.holidayYear}.`), '', false)}`,
    mount(root) {
      root.querySelector('[name=holidayYear]').addEventListener('change', (event) => { adminState.holidayYear = event.target.value; redessiner() })
      root.querySelector('[data-add-holiday]').addEventListener('click', () => openHolidayForm({ date: `${adminState.holidayYear}-01-01`, libelle: '' }))
      root.querySelectorAll('[data-edit-holiday]').forEach((node) => node.addEventListener('click', () => openHolidayForm(joursFeries.data.find((item) => item.id === Number(node.dataset.editHoliday)))))
      root.querySelectorAll('[data-delete-holiday]').forEach((node) => node.addEventListener('click', () => {
        const holiday = joursFeries.data.find((item) => item.id === Number(node.dataset.deleteHoliday))
        confirmer({
          titre: 'Supprimer le jour férié',
          message: `<p>Supprimer <b>${esc(holiday.libelle)}</b> du ${esc(fmt(holiday.date))} ?</p>`,
          bouton: button('Supprimer', { variant: 'danger', attrs: 'data-confirm' }),
          envoyer: () => api('DELETE', `${API.joursFeries}/${holiday.id}`),
          succes: 'Jour férié supprimé',
          apres: () => invalider(API.joursFeries),
        })
      }))
    },
  }
}

function openHolidayForm(holiday) {
  ouvrirFormulaire({
    titre: holiday.id ? 'Modifier le jour férié' : 'Nouveau jour férié',
    corps: `${field('Date', input(`name="date" type="date" required value="${esc(holiday.date || '')}"`))}${field('Intitulé', input(`name="libelle" required maxlength="100" value="${esc(holiday.libelle || '')}" placeholder="Ex. : Aïd el-Fitr"`))}`,
    envoyer: (data) => {
      const corps = { date: data.get('date') || null, libelle: data.get('libelle') }
      return holiday.id ? api('PUT', `${API.joursFeries}/${holiday.id}`, corps) : api('POST', API.joursFeries, corps)
    },
    succes: 'Jour férié enregistré',
    apres: () => invalider(API.joursFeries),
  })
}

/* ---------------------------------------------------------------- Journal des actions */

const ACTIONS_JOURNAL = { CREATION: 'Création', APPROBATION: 'Approbation', REFUS: 'Refus', ANNULATION: 'Annulation', OPTIMISATION: 'Optimisation', MODIFICATION: 'Modification', SUPPRESSION: 'Suppression' }

/** API du journal (M1), filtrée par employé concerné. */
const urlJournal = () => (adminState.journalEmploye ? `${API.journal}?${new URLSearchParams({ employe: adminState.journalEmploye })}` : API.journal)

export function logsPage() {
  const journal = lire(urlJournal())
  const employes = lire(API.employes)
  const nomParEmail = (email) => {
    if (!email) return 'Système'
    const e = (employes.data || []).find((x) => x.email?.toLowerCase() === email.toLowerCase())
    return e ? nomComplet(e) : email
  }
  const employeOptions = option('', 'Tous les employés', !adminState.journalEmploye) + [...(employes.data || [])].sort((a, b) => nomComplet(a).localeCompare(nomComplet(b), 'fr')).map((e) => option(e.email, nomComplet(e), e.email === adminState.journalEmploye)).join('')
  const entete = pageHeader('Journal des actions', '', select(employeOptions, 'name="journalEmploye" aria-label="Filtrer par employé"'))
  const attente = etatChargement(journal, employes)
  const rows = attente ? '' : journal.data.map((log) => `<tr>${td(esc(fmtTime(log.date)), 'whitespace-nowrap text-muted')}${td(esc(nomParEmail(log.auteur)), 'font-medium')}${td(badge(esc(ACTIONS_JOURNAL[log.action] || log.action), /REFUS|SUPPRESSION|ANNULATION/.test(log.action) ? 'red' : /APPROBATION|OPTIMISATION/.test(log.action) ? 'green' : 'slate'))}${td(log.employe ? esc(nomParEmail(log.employe)) : '<span class="text-muted">—</span>')}${td(esc(log.detail || ''))}</tr>`).join('')
  return {
    html: `${entete}${attente ? card(attente) : card(table(['Date', 'Auteur', 'Action', 'Employé concerné', 'Détail'], rows, adminState.journalEmploye ? 'Aucune action pour cet employé.' : 'Aucune action enregistrée.'), '', false)}`,
    mount(root) {
      root.querySelector('[name=journalEmploye]').addEventListener('change', (event) => { adminState.journalEmploye = event.target.value; redessiner() })
    },
  }
}

/* ---------------------------------------------------------------- E-mails (maquette, inchangé) */

export function mailsPage() {
  const { db, me } = store
  const list = db.mails.filter((mail) => mail.toId === me.id)
  return { html: `${pageHeader('Notifications par e-mail', 'Aperçu des notifications du compte : demande reçue, décision prise. Les mails envoyés sont dans MailHog.')}<div class="space-y-3">${list.length ? list.map((mail) => card(`<div class="flex items-start justify-between gap-3"><div><p class="font-semibold">${esc(mail.subject)}</p><p class="text-xs text-muted">À : ${esc(me.email)} · de : noreply@entreprise.tn</p></div><span class="whitespace-nowrap text-xs text-muted">${esc(fmtTime(mail.at))}</span></div><p class="mt-3 whitespace-pre-line text-sm text-muted">${esc(mail.body)}</p>`)).join('') : card('<p class="py-8 text-center text-sm text-muted">Aucun e-mail reçu pour le moment.</p>')}</div>` }
}
