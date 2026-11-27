// Écran manager : demandes en attente de l'équipe, boutons Approuver / Refuser,
// et suivi de ses propres demandes (validées par les RH).
// Même design que la maquette (design.css + composants de ui.js), branché sur /api/validations.
import { alertBox, avatar, badge, button, card, esc, field, icon, input, pageHeader, showModal, table, td, toast } from './ui.js'
import { fmt, fmtRange, fmtTime } from './core.js'

const API = '/api/validations'

const TYPE_LIBELLE = {
  CONGE_PAYE: 'Congé payé',
  CONGE_SANS_SOLDE: 'Congé sans solde',
  MALADIE: 'Maladie',
  CONGE_NAISSANCE: 'Congé de naissance',
  CONGE_DECES: 'Congé de décès',
}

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
  const data = await res.json().catch(() => null)
  if (!res.ok) {
    if (data?.message) throw new Error(data.message)
    if (res.status === 401) throw new Error('Votre session a expiré : reconnectez-vous.')
    if (res.status === 403) throw new Error('Accès réservé aux managers.')
    throw new Error(`Erreur inattendue du serveur (code ${res.status}).`)
  }
  return data
}

/* ---------------------------------------------------------------- État */

const state = { demandes: [], mesDemandes: [], chargement: true, erreur: '' }

async function charger() {
  try {
    const [demandes, mesDemandes] = await Promise.all([api('GET', API), api('GET', `${API}/mes-demandes`)])
    Object.assign(state, { demandes, mesDemandes, erreur: '' })
  } catch (e) {
    state.erreur = e.message
  } finally {
    state.chargement = false
    render()
  }
}

/* ---------------------------------------------------------------- Actions */

const jours = (n) => `${Number(n).toLocaleString('fr-FR', { maximumFractionDigits: 2 })} j`

function approuver(demande) {
  showModal({
    title: 'Approuver la demande',
    body: `<div data-erreur class="mb-3"></div><p class="text-sm">Approuver la demande de <b>${esc(demande.employeNom)}</b> (${esc(TYPE_LIBELLE[demande.type] || demande.type)}, ${esc(fmtRange(demande.dateDebut, demande.dateFin))}) ?</p>${demande.type === 'CONGE_PAYE' ? `<p class="mt-2 text-xs text-muted">${jours(demande.duree)} seront décomptés du solde (${jours(demande.soldeEmploye)} actuellement).</p>` : ''}`,
    footer: `${button('Annuler', { variant: 'secondary', attrs: 'data-cancel' })}${button('Approuver', { iconName: 'check', attrs: 'data-confirm' })}`,
    onOpen(root, close) {
      const confirmer = root.querySelector('[data-confirm]')
      root.querySelector('[data-cancel]').addEventListener('click', close)
      confirmer.addEventListener('click', async () => {
        confirmer.disabled = true
        try {
          await api('POST', `${API}/${demande.id}/approuver`)
          close()
          toast({ tone: 'ok', title: 'Demande approuvée', text: demande.employeNom })
          await charger()
        } catch (e) {
          root.querySelector('[data-erreur]').innerHTML = alertBox(esc(e.message), 'red', 'Approbation impossible')
          confirmer.disabled = false
        }
      })
    },
  })
}

function refuser(demande) {
  showModal({
    title: 'Refuser la demande',
    body: `<form id="refus-form" class="space-y-4"><div data-erreur></div><p class="text-sm">Demande de <b>${esc(demande.employeNom)}</b>.</p>${field("Motif (communiqué à l'employé)", input('name="motif" required maxlength="500" autofocus placeholder="Ex. : période de forte activité"'))}</form>`,
    footer: `${button('Annuler', { variant: 'secondary', attrs: 'type="button" data-cancel' })}${button('Confirmer le refus', { variant: 'danger', attrs: 'form="refus-form" type="submit" data-confirm' })}`,
    onOpen(root, close) {
      const form = root.querySelector('#refus-form')
      const confirmer = root.querySelector('[data-confirm]')
      root.querySelector('[data-cancel]').addEventListener('click', close)
      form.addEventListener('submit', async (event) => {
        event.preventDefault()
        confirmer.disabled = true
        try {
          await api('POST', `${API}/${demande.id}/refuser`, { motif: form.elements.motif.value })
          close()
          toast({ tone: 'ok', title: 'Demande refusée', text: demande.employeNom })
          await charger()
        } catch (e) {
          root.querySelector('[data-erreur]').innerHTML = alertBox(esc(e.message), 'red', 'Refus impossible')
          confirmer.disabled = false
        }
      })
    },
  })
}

/* ---------------------------------------------------------------- Mes demandes (décision des RH) */

const STATUT = {
  EN_ATTENTE: ['En attente des RH', 'amber'],
  APPROUVEE: ['Approuvée', 'green'],
  REFUSEE: ['Refusée', 'red'],
  ANNULEE: ['Annulée', 'slate'],
}

/** Refus des RH des 30 derniers jours, affichés en haut de l'écran pour que le manager les voie. */
function refusRecents() {
  const limite = Date.now() - 30 * 864e5
  return state.mesDemandes.filter((d) => d.statut === 'REFUSEE' && d.dateDecision && new Date(d.dateDecision).getTime() >= limite)
}

function mesDemandesSection() {
  const rows = state.mesDemandes.map((d) => {
    const [libelle, ton] = STATUT[d.statut] || [d.statut, 'slate']
    return `<tr class="hover:bg-slate-50/70">
      ${td(esc(TYPE_LIBELLE[d.type] || d.type))}
      ${td(esc(fmtRange(d.dateDebut, d.dateFin)), 'whitespace-nowrap')}
      ${td(jours(d.duree), 'whitespace-nowrap')}
      ${td(badge(libelle, ton))}
      ${td(d.statut === 'REFUSEE' && d.commentaireDecision
        ? `<span class="text-rose-700">Motif : ${esc(d.commentaireDecision)}</span>${d.dateDecision ? `<span class="block text-xs text-muted">le ${esc(fmtTime(d.dateDecision))}</span>` : ''}`
        : d.dateDecision ? `<span class="text-xs text-muted">le ${esc(fmtTime(d.dateDecision))}</span>` : '<span class="text-muted">—</span>')}
    </tr>`
  }).join('')
  return `<section id="mes-demandes" class="mt-8">
    <h2 class="mb-1 text-lg font-bold">Mes demandes</h2>
    <p class="mb-4 text-sm text-muted">Vos propres demandes, validées par les RH.</p>
    ${card(table(['Type', 'Période', 'Durée', 'Statut', 'Décision des RH'], rows, 'Aucune demande.'), '', false)}
  </section>`
}

/* ---------------------------------------------------------------- Page */

function contenu() {
  if (state.chargement) return card('<p class="py-8 text-center text-sm text-muted">Chargement des demandes…</p>')
  if (state.erreur) return `${alertBox(esc(state.erreur), 'red', 'Impossible de charger les demandes')}<div class="mt-4">${button('Réessayer', { variant: 'secondary', iconName: 'reset', attrs: 'data-retry' })}</div>`

  const aTraiter = state.demandes.filter((d) => !d.propreDemande)
  const rows = state.demandes.map((d) => `<tr class="hover:bg-slate-50/70">
    ${td(`<span class="flex items-center gap-2 font-medium">${avatar(d.employeNom, 26)}${esc(d.employeNom)}${d.propreDemande ? badge('Vous', 'brand') : ''}</span>`)}
    ${td(esc(TYPE_LIBELLE[d.type] || d.type))}
    ${td(esc(fmtRange(d.dateDebut, d.dateFin)), 'whitespace-nowrap')}
    ${td(`<span class="font-medium">${jours(d.duree)}</span>${d.type === 'CONGE_PAYE' ? `<span class="block text-xs text-muted">solde ${jours(d.soldeEmploye)}</span>` : ''}`, 'whitespace-nowrap')}
    ${td(d.justificatifFourni ? `${badge('Fourni', 'green')}${d.referenceJustificatif ? `<span class="mt-0.5 block text-xs text-muted">${esc(d.referenceJustificatif)}</span>` : ''}` : '<span class="text-muted">—</span>')}
    ${td(`<span title="${esc(fmtTime(d.dateCreation))}">${esc(fmt(d.dateCreation.slice(0, 10)))}</span>${d.motif ? `<span class="block max-w-sm truncate text-xs text-muted" title="${esc(d.motif)}">${esc(d.motif)}</span>` : ''}`)}
    ${td(d.propreDemande
      ? '<span class="text-xs text-muted">Traitée par les RH</span>'
      : `<div class="flex justify-end gap-2">${button('Approuver', { size: 'sm', iconName: 'check', attrs: `data-approuver="${d.id}"` })}${button('Refuser', { variant: 'danger', size: 'sm', attrs: `data-refuser="${d.id}"` })}</div>`, 'text-right')}
  </tr>`).join('')

  const refus = refusRecents()
  return `${refus.length ? `<div class="mb-4">${alertBox(refus.map((d) => `Votre demande (${esc(fmtRange(d.dateDebut, d.dateFin))}) a été refusée par les RH${d.commentaireDecision ? ` : « ${esc(d.commentaireDecision)} »` : ''}.`).join('<br>') + ' <a href="#mes-demandes" class="underline">Voir mes demandes</a>', 'red', refus.length > 1 ? 'Demandes refusées' : 'Demande refusée')}</div>` : ''}
    ${state.demandes.some((d) => d.propreDemande) ?`<div class="mb-4">${alertBox('Votre propre demande ne peut pas être validée par vous : elle est transmise aux RH.', 'blue')}</div>` : ''}
    ${card(table(['Employé', 'Type', 'Période', 'Durée', 'Justificatif', 'Déposée le', ''], rows, 'Aucune demande en attente dans votre équipe.'), '', false)}
    <p class="mt-3 text-xs text-muted">${aTraiter.length} demande${aTraiter.length > 1 ? 's' : ''} à traiter. Un congé payé approuvé est décompté du solde de l'employé.</p>
    ${mesDemandesSection()}`
}

const appRoot = document.querySelector('#app')

function render() {
  const nb = state.demandes.filter((d) => !d.propreDemande).length
  const nav = `<nav class="flex h-full flex-col bg-brand-900 text-brand-100">
    <div class="flex items-center gap-3 px-5 py-5 font-display text-lg font-bold text-white"><span class="flex size-9 items-center justify-center rounded-lg bg-white/10">${icon('calendar', 19)}</span>Présence</div>
    <div class="flex-1 space-y-0.5 overflow-y-auto px-3"><p class="mb-1 mt-5 px-3 text-[11px] font-semibold uppercase tracking-wider text-brand-400">Mon équipe</p>
      <a href="/pages/validations.html" aria-current="page" class="flex w-full items-center gap-3 rounded-lg bg-white px-3 py-2.5 text-sm font-medium text-brand-900">${icon('clipboard')}À valider${state.chargement ? '' : `<span class="ml-auto rounded-full bg-brand-500 px-2 text-[11px] text-white">${nb}</span>`}</a>
      <a href="#mes-demandes" class="flex w-full items-center gap-3 rounded-lg px-3 py-2.5 text-sm font-medium transition hover:bg-white/10">${icon('calendar')}Mes demandes${refusRecents().length ? `<span class="ml-auto rounded-full bg-rose-500 px-2 text-[11px] text-white">${refusRecents().length}</span>` : ''}</a>
    </div>
    <div class="border-t border-white/10 p-3"><div class="flex items-center gap-3 rounded-lg px-2 py-2">${avatar('M', 34)}<div class="min-w-0 flex-1"><p class="truncate text-sm font-semibold text-white">Espace manager</p><p class="text-xs text-brand-200">Validation des demandes</p></div></div><a href="/logout" class="mt-1 flex w-full items-center gap-3 rounded-lg px-3 py-2.5 text-sm font-medium text-brand-100 transition hover:bg-white/10 hover:text-white">${icon('logout')}Se déconnecter</a></div>
  </nav>`
  appRoot.innerHTML = `<div class="min-h-screen lg:pl-64">
    <aside class="fixed inset-y-0 left-0 hidden w-64 lg:block">${nav}</aside>
    <header class="sticky top-0 z-30 flex items-center justify-between border-b border-line bg-white/90 px-4 py-3 backdrop-blur lg:hidden"><span class="font-display font-bold">Présence · Manager</span><a href="/logout" class="text-sm text-muted">Se déconnecter</a></header>
    <main class="mx-auto max-w-6xl p-4 sm:p-8">
      ${pageHeader('Demandes à valider', 'Demandes en attente des employés de votre équipe.')}
      ${contenu()}
    </main>
  </div>`
  appRoot.querySelectorAll('[data-retry]').forEach((n) => n.addEventListener('click', () => { state.chargement = true; render(); charger() }))
  appRoot.querySelectorAll('[data-approuver]').forEach((n) => n.addEventListener('click', () => approuver(state.demandes.find((d) => d.id === Number(n.dataset.approuver)))))
  appRoot.querySelectorAll('[data-refuser]').forEach((n) => n.addEventListener('click', () => refuser(state.demandes.find((d) => d.id === Number(n.dataset.refuser)))))
}

render()
charger()
