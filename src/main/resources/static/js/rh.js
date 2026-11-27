// Écran RH : gestion des équipes, des employés et des jours fériés (M2, sprint 2),
// et validation des demandes des managers.
// Même design que la maquette (design.css + composants de ui.js), branché sur les API REST.
import { alertBox, avatar, badge, button, card, cx, esc, field, icon, input, option, pageHeader, select, showModal, table, td, toast } from './ui.js'
import { dow, fmt, fmtRange, fmtTime } from './core.js'

/* ---------------------------------------------------------------- API REST */

const API = { equipes: '/api/equipes', employes: '/api/employes', joursFeries: '/api/jours-feries', demandes: '/api/validations-rh' }

async function api(method, url, body) {
  let res
  try {
    res = await fetch(url, {
      method,
      headers: body ? { 'Content-Type': 'application/json', Accept: 'application/json' } : { Accept: 'application/json' },
      body: body ? JSON.stringify(body) : undefined,
    })
  } catch {
    throw new Error("Serveur injoignable : vérifiez que l'application est démarrée.")
  }
  if (res.status === 204) return null
  const data = await res.json().catch(() => null)
  if (!res.ok) {
    if (data?.message) throw new Error(data.message)
    if (res.status === 401) throw new Error('Votre session a expiré : reconnectez-vous.')
    if (res.status === 403) throw new Error('Accès réservé aux ressources humaines.')
    throw new Error(`Erreur inattendue du serveur (code ${res.status}).`)
  }
  return data
}

/* ---------------------------------------------------------------- État */

const state = {
  equipes: [],
  employes: [],
  joursFeries: [],
  demandes: [], // demandes en attente des managers
  chargement: true,
  erreur: '',
  filtreEquipe: '',
  filtreAnnee: '',
}

async function charger() {
  try {
    const [equipes, employes, joursFeries, demandes] = await Promise.all([
      api('GET', API.equipes), api('GET', API.employes), api('GET', API.joursFeries), api('GET', API.demandes),
    ])
    Object.assign(state, { equipes, employes, joursFeries, demandes, erreur: '' })
  } catch (e) {
    state.erreur = e.message
  } finally {
    state.chargement = false
    render()
  }
}

/* ---------------------------------------------------------------- Utilitaires */

const jours = (n) => `${Number(n).toLocaleString('fr-FR', { maximumFractionDigits: 2 })} j`
const ans = (n) => `${n} an${n > 1 ? 's' : ''}`
const jourSemaine = (iso) => new Date(iso + 'T00:00:00Z').toLocaleDateString('fr-FR', { weekday: 'long', timeZone: 'UTC' })
const aujourdhui = () => new Date().toISOString().slice(0, 10)
const nombre = (value) => (value === null || value === '' ? null : Number(value))
const actions = (attr, id, nom) => `<div class="flex justify-end gap-1">${button('', { variant: 'ghost', size: 'sm', iconName: 'edit', attrs: `data-edit-${attr}="${id}" aria-label="Modifier ${esc(nom)}" title="Modifier"` })}${button('', { variant: 'ghost', size: 'sm', iconName: 'trash', attrs: `data-delete-${attr}="${id}" aria-label="Supprimer ${esc(nom)}" title="Supprimer"` })}</div>`

/** Fenêtre de formulaire : l'erreur serveur s'affiche dans la fenêtre, qui reste ouverte. */
function ouvrirFormulaire({ titre, corps, envoyer, succes, onOpen }) {
  showModal({
    title: titre,
    body: `<form id="rh-form" class="space-y-4"><div data-form-error></div>${corps}</form>`,
    footer: `${button('Annuler', { variant: 'secondary', attrs: 'type="button" data-cancel' })}${button('Enregistrer', { attrs: 'form="rh-form" type="submit" data-save' })}`,
    onOpen(root, close) {
      const form = root.querySelector('#rh-form')
      const save = root.querySelector('[data-save]')
      root.querySelector('[data-cancel]').addEventListener('click', close)
      onOpen?.(form)
      form.addEventListener('submit', async (event) => {
        event.preventDefault()
        save.disabled = true
        try {
          await envoyer(new FormData(form))
          close()
          toast({ tone: 'ok', title: succes })
          await charger()
        } catch (e) {
          root.querySelector('[data-form-error]').innerHTML = alertBox(esc(e.message), 'red', 'Enregistrement impossible')
          save.disabled = false
        }
      })
    },
  })
}

/** Confirmation avant suppression. */
function confirmerSuppression({ titre, message, supprimer, succes }) {
  showModal({
    title: titre,
    body: `<div data-form-error class="mb-3"></div><p class="text-sm">${message}</p><p class="mt-2 text-xs text-muted">Cette action est définitive.</p>`,
    footer: `${button('Annuler', { variant: 'secondary', attrs: 'data-cancel' })}${button('Supprimer', { variant: 'danger', iconName: 'trash', attrs: 'data-confirm' })}`,
    onOpen(root, close) {
      const confirm = root.querySelector('[data-confirm]')
      root.querySelector('[data-cancel]').addEventListener('click', close)
      confirm.addEventListener('click', async () => {
        confirm.disabled = true
        try {
          await supprimer()
          close()
          toast({ tone: 'ok', title: succes })
          await charger()
        } catch (e) {
          root.querySelector('[data-form-error]').innerHTML = alertBox(esc(e.message), 'red', 'Suppression impossible')
        }
      })
    },
  })
}

/* ---------------------------------------------------------------- Équipes */

function equipesPage() {
  const rows = state.equipes.map((e) => `<tr class="hover:bg-slate-50/70">
    ${td(`<span class="font-semibold">${esc(e.nom)}</span>`)}
    ${td(badge(`${e.effectifMinimal} présent${e.effectifMinimal > 1 ? 's' : ''} minimum`, 'brand'))}
    ${td(`<span class="flex flex-wrap items-center gap-2">${e.nombreEmployes} employé${e.nombreEmployes > 1 ? 's' : ''}${e.nombreEmployes < e.effectifMinimal ? badge('Sous l’effectif minimal', 'amber') : ''}</span>`)}
    ${td(actions('equipe', e.id, e.nom), 'text-right')}
  </tr>`).join('')
  return {
    html: `${pageHeader('Équipes', "Définissez l'effectif minimal à garantir chaque jour ouvré pour chaque équipe.", button('Ajouter une équipe', { attrs: 'data-add-equipe', iconName: 'plus' }))}
      ${card(table(['Équipe', 'Effectif minimal', 'Membres', ''], rows, 'Aucune équipe pour le moment. Commencez par en ajouter une.'), '', false)}
      <p class="mt-3 text-xs text-muted">Une équipe ne peut être supprimée que lorsqu'elle ne contient plus aucun employé.</p>`,
    mount(root) {
      root.querySelector('[data-add-equipe]').addEventListener('click', () => formulaireEquipe({ effectifMinimal: 1 }))
      root.querySelectorAll('[data-edit-equipe]').forEach((n) => n.addEventListener('click', () => formulaireEquipe(state.equipes.find((e) => e.id === Number(n.dataset.editEquipe)))))
      root.querySelectorAll('[data-delete-equipe]').forEach((n) => n.addEventListener('click', () => {
        const equipe = state.equipes.find((e) => e.id === Number(n.dataset.deleteEquipe))
        confirmerSuppression({
          titre: "Supprimer l'équipe",
          message: `Supprimer l'équipe <b>${esc(equipe.nom)}</b> ?`,
          supprimer: () => api('DELETE', `${API.equipes}/${equipe.id}`),
          succes: 'Équipe supprimée',
        })
      }))
    },
  }
}

function formulaireEquipe(equipe) {
  const edition = Boolean(equipe.id)
  ouvrirFormulaire({
    titre: edition ? "Modifier l'équipe" : 'Nouvelle équipe',
    corps: `${field("Nom de l'équipe", input(`name="nom" required maxlength="100" value="${esc(equipe.nom || '')}" placeholder="Ex. : Support"`))}
      ${field('Effectif minimal', input(`name="effectifMinimal" type="number" min="1" step="1" required value="${equipe.effectifMinimal ?? 1}"`), 'Nombre minimum de présents chaque jour ouvré (au moins 1).')}`,
    envoyer: (data) => {
      const corps = { nom: data.get('nom'), effectifMinimal: nombre(data.get('effectifMinimal')) }
      return edition ? api('PUT', `${API.equipes}/${equipe.id}`, corps) : api('POST', API.equipes, corps)
    },
    succes: edition ? 'Équipe modifiée' : 'Équipe créée',
  })
}

/* ---------------------------------------------------------------- Employés */

function employesPage() {
  const liste = state.employes.filter((e) => !state.filtreEquipe || e.equipeId === Number(state.filtreEquipe))
  const rows = liste.map((e) => `<tr class="hover:bg-slate-50/70">
    ${td(esc(e.matricule), 'whitespace-nowrap font-mono text-xs text-muted')}
    ${td(`<span class="flex items-center gap-2 font-medium">${avatar(e.prenom, 26)}${esc(e.prenom)} ${esc(e.nom)}</span>`)}
    ${td(esc(e.email), 'text-muted')}
    ${td(esc(e.equipeNom))}
    ${td(jours(e.soldeConge), 'whitespace-nowrap')}
    ${td(`<span title="Embauché le ${esc(fmt(e.dateEmbauche))}">${ans(e.anciennete)}</span>`, 'whitespace-nowrap')}
    ${td(e.actif ? badge('Actif', 'green') : badge('Inactif'))}
    ${td(actions('employe', e.id, `${e.prenom} ${e.nom}`), 'text-right')}
  </tr>`).join('')
  const filtre = option('', 'Toutes les équipes', !state.filtreEquipe) + state.equipes.map((e) => option(e.id, e.nom, String(e.id) === state.filtreEquipe)).join('')
  const sansEquipe = !state.equipes.length
  return {
    html: `${pageHeader('Employés', 'Matricule, coordonnées, équipe, solde de congé payé et date d’embauche de chaque employé.', `<div class="w-44">${select(filtre, 'name="filtreEquipe" aria-label="Filtrer par équipe"')}</div>${button('Ajouter un employé', { attrs: `data-add-employe ${sansEquipe ? 'disabled' : ''}`, iconName: 'plus' })}`)}
      ${sansEquipe ? `<div class="mb-4">${alertBox("Créez d'abord une équipe : chaque employé doit appartenir à une équipe.", 'amber')}</div>` : ''}
      ${card(table(['Matricule', 'Employé', 'E-mail', 'Équipe', 'Solde congé payé', 'Ancienneté', 'Statut', ''], rows, state.filtreEquipe ? 'Aucun employé dans cette équipe.' : 'Aucun employé pour le moment.'), '', false)}
      <p class="mt-3 text-xs text-muted">L'ancienneté est calculée depuis la date d'embauche ; elle compte dans le score de priorité : 5 × rotation + min(ancienneté, 10).</p>`,
    mount(root) {
      root.querySelector('[name=filtreEquipe]').addEventListener('change', (ev) => { state.filtreEquipe = ev.target.value; render() })
      root.querySelector('[data-add-employe]').addEventListener('click', () => formulaireEmploye({ soldeConge: 0, actif: true, dateEmbauche: aujourdhui(), equipeId: Number(state.filtreEquipe) || state.equipes[0]?.id }))
      root.querySelectorAll('[data-edit-employe]').forEach((n) => n.addEventListener('click', () => formulaireEmploye(state.employes.find((e) => e.id === Number(n.dataset.editEmploye)))))
      root.querySelectorAll('[data-delete-employe]').forEach((n) => n.addEventListener('click', () => {
        const employe = state.employes.find((e) => e.id === Number(n.dataset.deleteEmploye))
        confirmerSuppression({
          titre: "Supprimer l'employé",
          message: `Supprimer <b>${esc(employe.prenom)} ${esc(employe.nom)}</b> (${esc(employe.matricule)}, ${esc(employe.email)}) ?`,
          supprimer: () => api('DELETE', `${API.employes}/${employe.id}`),
          succes: 'Employé supprimé',
        })
      }))
    },
  }
}

function formulaireEmploye(employe) {
  const edition = Boolean(employe.id)
  const equipes = state.equipes.map((e) => option(e.id, e.nom, e.id === employe.equipeId)).join('')
  ouvrirFormulaire({
    titre: edition ? "Modifier l'employé" : 'Nouvel employé',
    corps: `${field('Matricule', input(`name="matricule" required maxlength="30" value="${esc(employe.matricule || '')}" placeholder="Ex. : EMP-007"`), 'Identifiant unique de l’employé.')}
      <div class="grid grid-cols-2 gap-4">
        ${field('Prénom', input(`name="prenom" required maxlength="100" value="${esc(employe.prenom || '')}"`))}
        ${field('Nom', input(`name="nom" required maxlength="100" value="${esc(employe.nom || '')}"`))}
      </div>
      ${field('E-mail professionnel', input(`name="email" type="email" required maxlength="150" value="${esc(employe.email || '')}" placeholder="prenom@entreprise.tn"`), 'Sert plus tard à relier l’employé à son compte de connexion.')}
      ${field('Équipe', select(equipes, 'name="equipeId" required'))}
      <div class="grid grid-cols-2 gap-4">
        ${field('Solde de congé payé (jours)', input(`name="soldeConge" type="number" min="0" step="0.5" required value="${employe.soldeConge ?? 0}"`))}
        ${field("Date d'embauche", input(`name="dateEmbauche" type="date" required max="${aujourdhui()}" value="${esc(employe.dateEmbauche || '')}"`), 'L’ancienneté en est déduite.')}
      </div>
      <label class="flex cursor-pointer items-center gap-2 text-sm"><input type="checkbox" name="actif" class="size-4 accent-brand-700" ${employe.actif === false ? '' : 'checked'}> Employé actif</label>`,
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
      }
      return edition ? api('PUT', `${API.employes}/${employe.id}`, corps) : api('POST', API.employes, corps)
    },
    succes: edition ? 'Employé modifié' : 'Employé créé',
  })
}

/* ---------------------------------------------------------------- Jours fériés */

function joursFeriesPage() {
  const annees = [...new Set([...state.joursFeries.map((j) => j.date.slice(0, 4)), String(new Date().getFullYear()), String(new Date().getFullYear() + 1)])].sort()
  const liste = state.joursFeries.filter((j) => !state.filtreAnnee || j.date.startsWith(state.filtreAnnee))
  const rows = liste.map((j) => `<tr class="hover:bg-slate-50/70">
    ${td(esc(fmt(j.date)), 'whitespace-nowrap font-medium')}
    ${td(`<span class="capitalize">${esc(jourSemaine(j.date))}</span>`, 'text-muted')}
    ${td(esc(j.libelle))}
    ${td(dow(j.date) >= 5 ? badge('Week-end (sans effet)') : badge('Jour ouvré neutralisé', 'blue'))}
    ${td(actions('jour', j.id, j.libelle), 'text-right')}
  </tr>`).join('')
  const filtre = option('', 'Toutes les années', !state.filtreAnnee) + annees.map((a) => option(a, a, a === state.filtreAnnee)).join('')
  return {
    html: `${pageHeader('Jours fériés', 'Jours fériés tunisiens. Les fêtes religieuses dépendent du calendrier lunaire : à saisir chaque année.', `<div class="w-44">${select(filtre, 'name="filtreAnnee" aria-label="Filtrer par année"')}</div>${button('Ajouter un jour férié', { attrs: 'data-add-jour', iconName: 'plus' })}`)}
      ${card(table(['Date', 'Jour', 'Libellé', 'Effet', ''], rows, state.filtreAnnee ? `Aucun jour férié saisi pour ${state.filtreAnnee}.` : 'Aucun jour férié saisi.'), '', false)}
      <p class="mt-3 text-xs text-muted">Un jour férié tombant un jour ouvré n'est pas décompté dans la durée des congés.</p>`,
    mount(root) {
      root.querySelector('[name=filtreAnnee]').addEventListener('change', (ev) => { state.filtreAnnee = ev.target.value; render() })
      root.querySelector('[data-add-jour]').addEventListener('click', () => formulaireJour({ date: state.filtreAnnee ? `${state.filtreAnnee}-01-01` : '', libelle: '' }))
      root.querySelectorAll('[data-edit-jour]').forEach((n) => n.addEventListener('click', () => formulaireJour(state.joursFeries.find((j) => j.id === Number(n.dataset.editJour)))))
      root.querySelectorAll('[data-delete-jour]').forEach((n) => n.addEventListener('click', () => {
        const jour = state.joursFeries.find((j) => j.id === Number(n.dataset.deleteJour))
        confirmerSuppression({
          titre: 'Supprimer le jour férié',
          message: `Supprimer <b>${esc(jour.libelle)}</b> du ${esc(fmt(jour.date))} ?`,
          supprimer: () => api('DELETE', `${API.joursFeries}/${jour.id}`),
          succes: 'Jour férié supprimé',
        })
      }))
    },
  }
}

function formulaireJour(jour) {
  const edition = Boolean(jour.id)
  ouvrirFormulaire({
    titre: edition ? 'Modifier le jour férié' : 'Nouveau jour férié',
    corps: `${field('Date', input(`name="date" type="date" required value="${esc(jour.date || '')}"`), 'Une seule entrée par date.')}
      ${field('Libellé', input(`name="libelle" required maxlength="100" value="${esc(jour.libelle || '')}" placeholder="Ex. : Aïd el-Fitr"`))}`,
    envoyer: (data) => {
      const corps = { date: data.get('date') || null, libelle: data.get('libelle') }
      return edition ? api('PUT', `${API.joursFeries}/${jour.id}`, corps) : api('POST', API.joursFeries, corps)
    },
    succes: edition ? 'Jour férié modifié' : 'Jour férié ajouté',
  })
}

/* ---------------------------------------------------------------- Demandes des managers */

const TYPE_LIBELLE = {
  CONGE_PAYE: 'Congé payé',
  CONGE_SANS_SOLDE: 'Congé sans solde',
  MALADIE: 'Maladie',
  CONGE_NAISSANCE: 'Congé de naissance',
  CONGE_DECES: 'Congé de décès',
}

function demandesPage() {
  const rows = state.demandes.map((d) => `<tr class="hover:bg-slate-50/70">
    ${td(`<span class="flex items-center gap-2 font-medium">${avatar(d.employeNom, 26)}${esc(d.employeNom)}${badge('Manager', 'brand')}</span>`)}
    ${td(esc(TYPE_LIBELLE[d.type] || d.type))}
    ${td(esc(fmtRange(d.dateDebut, d.dateFin)), 'whitespace-nowrap')}
    ${td(`<span class="font-medium">${jours(d.duree)}</span>${d.type === 'CONGE_PAYE' ? `<span class="block text-xs text-muted">solde ${jours(d.soldeEmploye)}</span>` : ''}`, 'whitespace-nowrap')}
    ${td(d.justificatifFourni ? `${badge('Fourni', 'green')}${d.referenceJustificatif ? `<span class="mt-0.5 block text-xs text-muted">${esc(d.referenceJustificatif)}</span>` : ''}` : '<span class="text-muted">—</span>')}
    ${td(`<span title="${esc(fmtTime(d.dateCreation))}">${esc(fmt(d.dateCreation.slice(0, 10)))}</span>${d.motif ? `<span class="block max-w-sm truncate text-xs text-muted" title="${esc(d.motif)}">${esc(d.motif)}</span>` : ''}`)}
    ${td(`<div class="flex justify-end gap-2">${button('Approuver', { size: 'sm', iconName: 'check', attrs: `data-approuver="${d.id}"` })}${button('Refuser', { variant: 'danger', size: 'sm', attrs: `data-refuser="${d.id}"` })}</div>`, 'text-right')}
  </tr>`).join('')
  return {
    html: `${pageHeader('Demandes à valider', 'Demandes des managers : un manager ne valide pas sa propre demande, elle est traitée par les RH.')}
      ${card(table(['Manager', 'Type', 'Période', 'Durée', 'Justificatif', 'Déposée le', ''], rows, 'Aucune demande de manager en attente.'), '', false)}
      <p class="mt-3 text-xs text-muted">Les demandes des employés sont validées par le manager de leur équipe. Un congé payé approuvé est décompté du solde.</p>`,
    mount(root) {
      const trouver = (id) => state.demandes.find((d) => d.id === Number(id))
      root.querySelectorAll('[data-approuver]').forEach((n) => n.addEventListener('click', () => approuverDemande(trouver(n.dataset.approuver))))
      root.querySelectorAll('[data-refuser]').forEach((n) => n.addEventListener('click', () => refuserDemande(trouver(n.dataset.refuser))))
    },
  }
}

function approuverDemande(d) {
  confirmerDecision({
    titre: 'Approuver la demande',
    message: `Approuver la demande de <b>${esc(d.employeNom)}</b> (${esc(TYPE_LIBELLE[d.type] || d.type)}, ${esc(fmtRange(d.dateDebut, d.dateFin))}) ?${d.type === 'CONGE_PAYE' ? `<br><span class="text-xs text-muted">${jours(d.duree)} seront décomptés du solde (${jours(d.soldeEmploye)} actuellement).</span>` : ''}`,
    bouton: button('Approuver', { iconName: 'check', attrs: 'data-confirm' }),
    envoyer: () => api('POST', `${API.demandes}/${d.id}/approuver`),
    succes: 'Demande approuvée',
  })
}

function refuserDemande(d) {
  ouvrirFormulaire({
    titre: 'Refuser la demande',
    corps: `<p class="text-sm">Demande de <b>${esc(d.employeNom)}</b>.</p>
      ${field("Motif (communiqué au manager)", input('name="motif" required maxlength="500" placeholder="Ex. : période de forte activité"'))}`,
    envoyer: (data) => api('POST', `${API.demandes}/${d.id}/refuser`, { motif: data.get('motif') }),
    succes: 'Demande refusée',
  })
}

/** Confirmation d'une décision : l'erreur serveur s'affiche dans la fenêtre. */
function confirmerDecision({ titre, message, bouton, envoyer, succes }) {
  showModal({
    title: titre,
    body: `<div data-form-error class="mb-3"></div><p class="text-sm">${message}</p>`,
    footer: `${button('Annuler', { variant: 'secondary', attrs: 'data-cancel' })}${bouton}`,
    onOpen(root, close) {
      const confirm = root.querySelector('[data-confirm]')
      root.querySelector('[data-cancel]').addEventListener('click', close)
      confirm.addEventListener('click', async () => {
        confirm.disabled = true
        try {
          await envoyer()
          close()
          toast({ tone: 'ok', title: succes })
          await charger()
        } catch (e) {
          root.querySelector('[data-form-error]').innerHTML = alertBox(esc(e.message), 'red', 'Décision impossible')
          confirm.disabled = false
        }
      })
    },
  })
}

/* ---------------------------------------------------------------- Mise en page */

const sections = [
  { path: '/demandes', label: 'Demandes à valider', icon: 'clipboard', page: demandesPage, total: () => state.demandes.length },
  { path: '/equipes', label: 'Équipes', icon: 'team', page: equipesPage, total: () => state.equipes.length },
  { path: '/employes', label: 'Employés', icon: 'users', page: employesPage, total: () => state.employes.length },
  { path: '/jours-feries', label: 'Jours fériés', icon: 'holiday', page: joursFeriesPage, total: () => state.joursFeries.length },
]
const appRoot = document.querySelector('#app')
let mobileOpen = false
const currentPath = () => (sections.some((s) => s.path === location.hash.slice(1)) ? location.hash.slice(1) : '/equipes')

function navigation(path) {
  const links = sections.map((s) => `<button data-route="${s.path}" aria-current="${path === s.path ? 'page' : 'false'}" class="${cx('flex w-full cursor-pointer items-center gap-3 rounded-lg px-3 py-2.5 text-sm font-medium transition', path === s.path ? 'bg-white text-brand-900' : 'hover:bg-white/10')}">${icon(s.icon)}${esc(s.label)}${state.chargement ? '' : `<span class="ml-auto rounded-full bg-brand-500 px-2 text-[11px] text-white">${s.total()}</span>`}</button>`).join('')
  return `<nav class="flex h-full flex-col bg-brand-900 text-brand-100">
    <div class="flex items-center gap-3 px-5 py-5 font-display text-lg font-bold text-white"><span class="flex size-9 items-center justify-center rounded-lg bg-white/10">${icon('calendar', 19)}</span>Présence</div>
    <div class="flex-1 space-y-0.5 overflow-y-auto px-3"><p class="mb-1 mt-5 px-3 text-[11px] font-semibold uppercase tracking-wider text-brand-400">Administration</p>${links}</div>
    <div class="border-t border-white/10 p-3"><div class="flex items-center gap-3 rounded-lg px-2 py-2">${avatar('RH', 34)}<div class="min-w-0 flex-1"><p class="truncate text-sm font-semibold text-white">Espace RH</p><p class="text-xs text-brand-200">Ressources humaines</p></div></div><a href="/logout" class="mt-1 flex w-full items-center gap-3 rounded-lg px-3 py-2.5 text-sm font-medium text-brand-100 transition hover:bg-white/10 hover:text-white">${icon('logout')}Se déconnecter</a></div>
  </nav>`
}

function contenu(section) {
  if (state.chargement) return { html: card('<p class="py-8 text-center text-sm text-muted">Chargement des données…</p>') }
  if (state.erreur) {
    return {
      html: `${pageHeader(section.label)}${alertBox(esc(state.erreur), 'red', 'Impossible de charger les données')}<div class="mt-4">${button('Réessayer', { variant: 'secondary', iconName: 'reset', attrs: 'data-retry' })}</div>`,
      mount(root) { root.querySelector('[data-retry]').addEventListener('click', () => { state.chargement = true; render(); charger() }) },
    }
  }
  return section.page()
}

function render() {
  const path = currentPath()
  const section = sections.find((s) => s.path === path)
  const page = contenu(section)
  const side = navigation(path)
  document.title = `${section.label} · Espace RH · Présence`
  appRoot.innerHTML = `<div class="min-h-screen lg:pl-64">
    <aside class="fixed inset-y-0 left-0 hidden w-64 lg:block">${side}</aside>
    ${mobileOpen ? `<div class="fixed inset-0 z-40 bg-ink/50" data-mobile-backdrop><aside class="h-full w-72">${side}</aside></div>` : ''}
    <header class="sticky top-0 z-30 flex items-center justify-between border-b border-line bg-white/90 px-4 py-3 backdrop-blur lg:hidden"><button data-mobile-menu aria-label="Menu" class="cursor-pointer rounded-md p-1.5 hover:bg-slate-100">${icon(mobileOpen ? 'close' : 'menu', 20)}</button><span class="font-display font-bold">Présence · RH</span>${avatar('RH')}</header>
    <main class="mx-auto max-w-6xl p-4 sm:p-8" id="page-content">${page.html}</main>
  </div>`
  page.mount?.(appRoot.querySelector('#page-content'))
  appRoot.querySelector('[data-mobile-menu]').addEventListener('click', () => { mobileOpen = !mobileOpen; render() })
  appRoot.querySelector('[data-mobile-backdrop]')?.addEventListener('click', (ev) => { if (ev.target === ev.currentTarget) { mobileOpen = false; render() } })
}

document.addEventListener('click', (event) => {
  const route = event.target.closest('[data-route]')
  if (!route) return
  event.preventDefault()
  mobileOpen = false
  if (currentPath() === route.dataset.route) render()
  else location.hash = route.dataset.route
})
addEventListener('hashchange', render)

render()
charger()
