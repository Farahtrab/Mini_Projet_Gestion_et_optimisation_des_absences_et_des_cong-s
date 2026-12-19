import {
  MAX_PAID_CONSECUTIVE, NEEDS_PROOF, NOTICE_DAYS, SENSITIVE, TYPE_LABEL, addDays, coverageIssues, dow, fmt, fmtLong,
  fmtRange, fmtTime, isWorking, members, monthDays, monthLabel, teamOf, todayStr, userOf, validateEntry, workingDays,
} from '../core.js'
import { store } from '../store.js'
import {
  alertBox, avatar, badge, button, card, esc, field, icon, input, option, pageHeader, select, showModal, table, td, toast,
} from '../ui.js'
import { canSeeMotive, openRequestDetail, requestsTable, typeLabel } from '../common.js'
import { TYPE_LIBELLE, api, confirmer, etatChargement, jours, lire, ouvrirFormulaire } from '../serveur.js'

const calendarState = { ym: '2027-07', teamId: '', showPending: true }
const approvalsState = { tab: 'todo', employee: '', type: '', from: '', to: '' }

export function newRequestPage() {
  const { db, me } = store
  const isHr = me.role === 'hr'
  const employees = db.users.filter((user) => user.role !== 'hr')
  const aujourdhui = todayStr()
  const employeeControl = isHr ? field('Employé', select(employees.map((user) => option(user.id, user.name)).join(''), 'name="userId"')) : `<input type="hidden" name="userId" value="${me.id}">`
  const typeOptions = Object.entries(TYPE_LABEL).map(([value, label]) => option(value, label)).join('')
  return {
    html: `${pageHeader(isHr ? 'Saisir une absence' : 'Nouvelle demande', "Les règles de gestion sont vérifiées à l'enregistrement. Seuls les jours ouvrés sont comptés.")}<div class="grid gap-6 lg:grid-cols-[1fr_340px]">${card(`<form id="request-form" class="space-y-5">${employeeControl}${field("Type d'absence", select(typeOptions, 'name="type"'))}<div class="grid gap-4 sm:grid-cols-2">${field('Date de début', input('name="start" type="date" required'))}${field('Date de fin', input('name="end" type="date" required'))}</div><div id="proof-fields" class="hidden rounded-lg border border-line bg-slate-50 p-4"><label class="flex cursor-pointer items-center gap-3 text-sm font-medium"><input name="proof" type="checkbox" class="size-4 accent-brand-700">Justificatif fourni</label><div class="mt-3">${field('Référence du justificatif', input('name="proofRef" disabled placeholder="certificat médical n° …"'), "Visible uniquement du manager de l'équipe et des RH.")}</div></div>${isHr ? `<label id="historical-field" class="flex cursor-pointer items-start gap-3 text-sm"><input name="historical" type="checkbox" class="mt-0.5 size-4 accent-brand-700"><span><span class="font-medium">Saisie historique approuvée</span><span class="block text-xs text-muted">Enregistre un congé déjà accordé et terminé (avant le ${fmt(aujourdhui)}), sans délai de prévenance ni décompte du solde.</span></span></label>` : ''}<div id="request-errors"></div><div class="flex justify-end gap-2 border-t border-line pt-4">${button('Annuler', { variant: 'secondary', attrs: `type="button" data-route="${isHr ? '/' : '/mine'}"` })}${button('Envoyer la demande', { attrs: 'type="submit" id="submit-request"' })}</div></form>`)}<aside class="space-y-4">${card(`<h2 class="font-bold">Récapitulatif</h2><div id="request-summary" class="mt-3 text-sm text-muted">Sélectionnez une période.</div>`)}<div id="request-preview"></div><div id="coverage-hint"></div>${card(`<h2 class="text-sm font-bold">Règles applicables</h2><ul class="mt-2 space-y-1.5 text-[13px] text-muted"><li>Congé payé : délai de ${NOTICE_DAYS} jours, ${MAX_PAID_CONSECUTIVE} jours ouvrés maximum, décompté du solde.</li><li>Maladie, naissance, décès : déclaration sans délai, justificatif obligatoire, puis validation.</li><li>Congé sans solde : sans décompte.</li></ul>`)}</aside></div>`,
    mount(root) {
      const form = root.querySelector('#request-form')
      const type = form.elements.type
      const start = form.elements.start
      const end = form.elements.end
      const proof = form.elements.proof
      const proofRef = form.elements.proofRef
      const historical = form.elements.historical
      const update = () => {
        if (start.value && (!end.value || end.value < start.value)) end.value = start.value
        end.min = start.value
        const needsProof = NEEDS_PROOF.includes(type.value)
        root.querySelector('#proof-fields').classList.toggle('hidden', !needsProof)
        if (!needsProof) { proof.checked = false; proofRef.value = ''; proofRef.disabled = true }
        else proofRef.disabled = !proof.checked
        root.querySelector('#historical-field')?.classList.toggle('hidden', type.value !== 'paid')
        if (historical && type.value !== 'paid') historical.checked = false
        root.querySelector('#submit-request').textContent = historical?.checked ? "Enregistrer l'absence" : 'Envoyer la demande'
        const userId = form.elements.userId.value
        const target = userOf(db, userId)
        const days = start.value && end.value && end.value >= start.value ? workingDays(start.value, end.value, db.holidays) : []
        root.querySelector('#request-summary').innerHTML = days.length ? `<dl class="space-y-2"><div class="flex justify-between"><dt class="text-muted">Durée</dt><dd class="font-semibold">${days.length} jour(s)</dd></div><div class="flex justify-between"><dt class="text-muted">Période</dt><dd>${esc(fmtRange(start.value, end.value))}</dd></div><div class="flex justify-between"><dt class="text-muted">Décompte</dt><dd>${type.value === 'paid' ? `${days.length} j` : 'Aucun'}</dd></div>${type.value === 'paid' ? `<div class="flex justify-between"><dt class="text-muted">Solde après</dt><dd class="font-semibold">${target.balance - days.length} j</dd></div>` : ''}</dl>` : 'Sélectionnez une période.'

        // Appel en direct vers le contrôleur Java DemandeController pour valider les jours ouvrés officiels
        if (start.value && end.value && end.value >= start.value) {
          fetch(`/api/demandes/calculer-duree?debut=${start.value}&fin=${end.value}`)
            .then((res) => res.json())
            .then((dureeJava) => {
              const el = root.querySelector('#request-summary dd.font-semibold')
              if (el && typeof dureeJava === 'number') {
                el.textContent = `${dureeJava} jour(s) ouvré(s)`
              }
            })
            .catch(() => { })
        }
        const params = { userId, type: type.value, start: start.value, end: end.value, proof: proof.checked, proofRef: proofRef.value, historical: historical?.checked }
        const warnings = start.value && end.value ? validateEntry(db, params).filter((error) => !/Justificatif/.test(error) || proof.checked) : []
        root.querySelector('#request-preview').innerHTML = warnings.length ? alertBox(`<ul class="list-disc pl-5">${warnings.map((warning) => `<li>${esc(warning)}</li>`).join('')}</ul>`, 'amber', "Points d'attention") : ''
        const issues = type.value === 'paid' && days.length && target.teamId ? coverageIssues(db, target.teamId, target.id, days) : []
        root.querySelector('#coverage-hint').innerHTML = issues.length ? alertBox(`Cette période passerait l'équipe sous son effectif minimal (${issues.length} jour(s)). Le valideur devra confirmer.`, 'blue', 'Effectif minimal') : ''
      }
      form.addEventListener('input', update)
      form.addEventListener('change', update)
      proof.addEventListener('change', () => { proofRef.disabled = !proof.checked; if (!proof.checked) proofRef.value = '' })
      form.addEventListener('submit', async (event) => {
        event.preventDefault()
        const params = { userId: form.elements.userId.value, type: type.value, start: start.value, end: end.value || start.value, proof: proof.checked, proofRef: proofRef.value, historical: historical?.checked || false }
        const envoyer = root.querySelector('#submit-request')
        envoyer.disabled = true
        const result = await store.submit(params)
        envoyer.disabled = false
        if (result.ok) {
          toast({ tone: 'ok', title: params.historical ? 'Absence enregistrée' : 'Demande envoyée', text: params.historical ? '' : 'Le valideur autorisé a été notifié par e-mail.' })
          location.hash = isHr ? '/calendar' : '/mine'
        } else {
          root.querySelector('#request-errors').innerHTML = alertBox(`<ul class="list-disc pl-5">${result.errors.map((error) => `<li>${esc(error)}</li>`).join('')}</ul>`, 'red', 'Demande refusée à la saisie')
          toast({ tone: 'err', title: 'Demande refusée', text: result.errors[0] })
        }
      })
      update()
    },
  }
}

export function myRequestsPage() {
  const { db, me } = store
  const renderRows = (root) => {
    const status = root.querySelector('[name=status]').value
    const type = root.querySelector('[name=type]').value
    const period = root.querySelector('[name=period]').value
    const list = db.reqs.filter((request) => request.userId === me.id && (!status || request.status === status) && (!type || request.type === type) && (!period || request.start.startsWith(period) || request.end.startsWith(period)))
    const actions = (request) => request.status === 'pending'
      ? button('Annuler', { variant: 'danger', size: 'sm', attrs: `data-cancel="${request.id}"` })
      : ''
    root.querySelector('#my-requests-table').innerHTML = requestsTable(list, { showUser: false, actions })
    root.querySelectorAll('[data-cancel]').forEach((btn) => {
      btn.addEventListener('click', async (e) => {
        e.stopPropagation()
        if (!confirm('Voulez-vous vraiment annuler cette demande ?')) return
        btn.disabled = true
        try {
          await store.cancel(btn.dataset.cancel)
          toast({ tone: 'ok', title: 'Demande annulée', text: 'Aucun impact sur votre solde.' })
        } catch (erreur) {
          btn.disabled = false
          toast({ tone: 'err', title: 'Annulation impossible', text: erreur.message })
        }
      })
    })
  }
  return {
    html: `${pageHeader('Mes demandes', 'Historique de vos absences, statuts et durées.', button('Nouvelle demande', { attrs: 'data-route="/new"', iconName: 'plus' }))}${card(`<div class="grid gap-3 sm:grid-cols-3">${field('Statut', select([option('', 'Tous les statuts'), option('pending', 'En attente'), option('approved', 'Approuvées'), option('rejected', 'Refusées'), option('cancelled', 'Annulées')].join(''), 'name="status"'))}${field('Type', select(option('', 'Tous les types') + Object.entries(TYPE_LABEL).map(([value, label]) => option(value, label)).join(''), 'name="type"'))}${field('Mois', input('name="period" type="month"'))}</div>`, 'mb-4')}<div id="my-requests-table" class="rounded-xl border border-line bg-white"></div>`,
    mount(root) { root.querySelectorAll('select,input').forEach((control) => control.addEventListener('change', () => renderRows(root))); renderRows(root) },
  }
}

// Validation des demandes (M2) : maquette branchée sur /api/validations (manager)
// et /api/validations-rh (RH : demandes des managers). L'alerte d'effectif minimal (RG-09) et les
// dates alternatives (RG-10) viennent des règles du binôme B.
export function approvalsPage() {
  const { db, me } = store
  const isHr = me.role === 'hr'
  const url = isHr ? '/api/validations-rh' : '/api/validations'
  const demandes = lire(url)
  const mesDemandes = isHr ? { data: [], erreur: '', chargement: false } : lire('/api/validations/mes-demandes')
  const entete = pageHeader(isHr ? 'Demandes' : 'Demandes à valider', isHr ? 'Vous validez toutes les demandes des managers. Les demandes des employés sont traitées par leur manager.' : 'Vous validez toutes les demandes des employés de votre équipe.')
  const attente = etatChargement(demandes, mesDemandes)
  if (attente) return { html: `${entete}${card(attente)}` }

  const scope = demandes.data.filter((d) => (!approvalsState.employee || String(d.employeId) === approvalsState.employee) && (!approvalsState.type || d.type === approvalsState.type) && (!approvalsState.from || d.dateFin >= approvalsState.from) && (!approvalsState.to || d.dateDebut <= approvalsState.to))
  const todo = demandes.data.filter((d) => !d.propreDemande)
  const critiques = new Map(todo.map((d) => [d.id, lire(urlJoursCritiques(d.id))]))
  const enSousEffectif = todo.filter((d) => critiques.get(d.id).data?.length)
  const bandeauEffectif = enSousEffectif.length ? `<div class="mb-4">${alertBox(`${enSousEffectif.length} demande(s) en attente ferai(en)t passer l'équipe sous son effectif minimal (RG-09). Elles sont signalées ci-dessous.`, 'amber', "Alerte effectif minimal de l'équipe")}</div>` : ''
  const employes = [...new Map(demandes.data.map((d) => [d.employeId, d.employeNom])).entries()].sort((a, b) => a[1].localeCompare(b[1], 'fr'))
  const rows = scope.map((d) => `<tr class="hover:bg-slate-50/70">
    ${td(`<span class="flex items-center gap-2 font-medium">${avatar(d.employeNom, 26)}${esc(d.employeNom)}${d.propreDemande ? badge('Vous', 'brand') : isHr ? badge('Manager', 'brand') : ''}</span>`)}
    ${td(esc(TYPE_LIBELLE[d.type] || d.type))}
    ${td(esc(fmtRange(d.dateDebut, d.dateFin)), 'whitespace-nowrap')}
    ${td(`<span class="font-medium">${jours(d.duree)}</span>${d.type === 'CONGE_PAYE' ? `<span class="block text-xs text-muted">solde ${jours(d.soldeEmploye)}</span>` : ''}`, 'whitespace-nowrap')}
    ${td(d.justificatifFourni ? `${badge('Fourni', 'green')}${d.referenceJustificatif ? `<span class="mt-0.5 block text-xs text-muted">${esc(d.referenceJustificatif)}</span>` : ''}` : '<span class="text-muted">—</span>')}
    ${td(`<span title="${esc(fmtTime(d.dateCreation))}">${esc(fmt(d.dateCreation.slice(0, 10)))}</span>${d.motif ? `<span class="block max-w-sm truncate text-xs text-muted" title="${esc(d.motif)}">${esc(d.motif)}</span>` : ''}`)}
    ${td(d.propreDemande ? '<span class="text-xs text-muted">Traitée par les RH</span>' : `<div class="flex items-center justify-end gap-2">${critiques.get(d.id)?.data?.length ? badge(`Sous-effectif (${critiques.get(d.id).data.length} j)`, 'amber') : ''}${button('Approuver', { size: 'sm', attrs: `data-approve="${d.id}"`, iconName: 'check' })}${button('Refuser', { variant: 'danger', size: 'sm', attrs: `data-reject="${d.id}"` })}</div>`, 'text-right')}
  </tr>`).join('')

  // Manager : refus des RH sur ses propres demandes (30 derniers jours).
  const limite = Date.now() - 30 * 864e5
  const refus = mesDemandes.data.filter((d) => d.statut === 'REFUSEE' && d.dateDecision && new Date(d.dateDecision).getTime() >= limite)
  const bandeauRefus = refus.length ? `<div class="mb-4">${alertBox(refus.map((d) => `Votre demande (${esc(fmtRange(d.dateDebut, d.dateFin))}) a été refusée par les RH${d.commentaireDecision ? ` : « ${esc(d.commentaireDecision)} »` : ''}.`).join('<br>'), 'red', refus.length > 1 ? 'Demandes refusées' : 'Demande refusée')}</div>` : ''
  const choixEmploye = option('', isHr ? 'Tous les managers' : 'Tous les employés') + employes.map(([id, nom]) => option(id, nom, approvalsState.employee === String(id))).join('')
  const choixType = option('', 'Tous les types') + Object.entries(TYPE_LIBELLE).map(([value, label]) => option(value, label, approvalsState.type === value)).join('')

  const onglets = `<div class="mb-4 inline-flex rounded-lg border border-line bg-white p-1 text-sm"><button data-tab="todo" class="cursor-pointer rounded-md px-3 py-1.5 font-medium ${approvalsState.tab === 'todo' ? 'bg-brand-700 text-white' : 'text-muted'}">À traiter (${todo.length})</button><button data-tab="all" class="cursor-pointer rounded-md px-3 py-1.5 font-medium ${approvalsState.tab === 'all' ? 'bg-brand-700 text-white' : 'text-muted'}">Toutes les demandes</button></div>`
  const changerOnglet = (root) => root.querySelectorAll('[data-tab]').forEach((node) => node.addEventListener('click', () => { approvalsState.tab = node.dataset.tab; window.dispatchEvent(new Event('app:render')) }))
  if (approvalsState.tab === 'all') return { html: `${entete}${onglets}${card(requestsTable(db.reqs), '', false)}`, mount: changerOnglet }

  return {
    html: `${entete}${onglets}${card(`<div class="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">${field(isHr ? 'Manager' : 'Employé', select(choixEmploye, 'name="employee"'))}${field('Type', select(choixType, 'name="type"'))}${field('Du', input(`name="from" type="date" value="${approvalsState.from}"`))}${field('Au', input(`name="to" type="date" value="${approvalsState.to}"`))}</div>`, 'mb-4')}${bandeauEffectif}${bandeauRefus}${demandes.data.some((d) => d.propreDemande) ? `<div class="mb-4">${alertBox('Votre propre demande ne peut pas être validée par vous : elle est transmise aux RH.', 'blue')}</div>` : ''}${card(table([isHr ? 'Manager' : 'Employé', 'Type', 'Période', 'Durée', 'Justificatif', 'Déposée le', ''], rows, isHr ? 'Aucune demande de manager en attente.' : 'Aucune demande en attente dans votre équipe.'), '', false)}<p class="mt-3 text-xs text-muted">Un congé payé approuvé est décompté du solde de l'employé.</p>`,
    mount(root) {
      changerOnglet(root)
      const trouver = (id) => demandes.data.find((d) => d.id === Number(id))
      root.querySelectorAll('[name=employee],[name=type],[name=from],[name=to]').forEach((node) => node.addEventListener('change', () => { approvalsState[node.name] = node.value; window.dispatchEvent(new Event('app:render')) }))
      root.querySelectorAll('[data-approve]').forEach((node) => node.addEventListener('click', () => approveRequest(url, trouver(node.dataset.approve))))
      root.querySelectorAll('[data-reject]').forEach((node) => node.addEventListener('click', () => rejectRequest(url, trouver(node.dataset.reject))))
    },
  }
}

const urlJoursCritiques = (id) => `/api/demandes/${id}/jours-critiques`
const apresDecision = () => store.actualiser()
const resumeDemande = (d) => `${esc(TYPE_LIBELLE[d.type] || d.type)}, ${esc(fmtRange(d.dateDebut, d.dateFin))}`
const decompte = (d) => d.type === 'CONGE_PAYE' ? `<p class="mt-2 text-xs text-muted">${jours(d.duree)} seront décomptés du solde (${jours(d.soldeEmploye)} actuellement).</p>` : ''

async function approveRequest(url, d) {
  let critiques
  try {
    critiques = await api('GET', urlJoursCritiques(d.id))
  } catch (erreur) {
    toast({ tone: 'err', title: 'Vérification impossible', text: erreur.message })
    return
  }
  if (critiques.length) { approuverMalgreSousEffectif(url, d, critiques); return }
  confirmer({
    titre: 'Approuver la demande',
    message: `<p>Approuver la demande de <b>${esc(d.employeNom)}</b> (${resumeDemande(d)}) ?</p>${decompte(d)}`,
    bouton: button('Approuver', { iconName: 'check', attrs: 'data-confirm' }),
    envoyer: () => api('POST', `${url}/${d.id}/approuver`),
    succes: 'Demande approuvée',
    apres: apresDecision,
  })
}

/** RG-09 : la liste des jours en sous-effectif est montrée, et le serveur exige une confirmation explicite. */
function approuverMalgreSousEffectif(url, d, critiques) {
  const equipe = userOf(store.db, String(d.employeId))?.teamId
  const presences = new Map(coverageIssues(store.db, equipe, String(d.employeId), critiques, String(d.id)).map((jour) => [jour.date, jour]))
  const lignes = critiques.map((jour) => {
    const presence = presences.get(jour)
    return `<li class="flex items-center justify-between px-4 py-2.5"><span class="font-medium capitalize">${esc(fmtLong(jour))}</span>${badge(presence ? `${presence.present} présent(s) sur ${presence.min} requis` : 'Sous-effectif', 'red')}</li>`
  }).join('')
  confirmer({
    titre: 'Effectif minimal non respecté (RG-09)',
    message: `${alertBox(`Cette approbation fait passer l'équipe sous son effectif minimal (${critiques.length} jour(s)).`, 'amber', `Approuver la demande de ${esc(d.employeNom)} ?`)}<p class="mt-3">${resumeDemande(d)}</p>${decompte(d)}<ul class="mt-4 divide-y divide-line rounded-lg border border-line">${lignes}</ul><div class="mt-4 rounded-lg border border-brand-200 bg-brand-50 p-4"><p class="font-semibold text-brand-800">Dates alternatives suggérées (RG-10)</p><p class="mb-2 text-xs text-brand-700">Même durée en jours ouvrés, effectif minimal respecté.</p><div id="zone-dates-alternatives" class="text-muted">Recherche en cours…</div></div>`,
    bouton: button("Confirmer l'approbation", { iconName: 'check', attrs: 'data-confirm' }),
    envoyer: () => api('POST', `${url}/${d.id}/approuver?confirmer=true`),
    succes: 'Demande approuvée après confirmation',
    apres: apresDecision,
  })
  chargerDatesAlternatives(url, d)
}

async function chargerDatesAlternatives(url, d) {
  let html
  let periode = null
  try {
    const reponse = await api('GET', `/api/demandes/${d.id}/dates-alternatives`)
    periode = reponse.disponible ? fmtRange(reponse.dateDebut, reponse.dateFin) : null
    html = periode
      ? `<p class="font-medium text-brand-900">${esc(periode)}</p>${button('Refuser en proposant ces dates', { variant: 'secondary', size: 'sm', attrs: 'data-proposer', className: 'mt-2' })}`
      : esc(reponse.message)
  } catch (erreur) {
    html = esc(erreur.message)
  }
  const zone = document.getElementById('zone-dates-alternatives')
  if (!zone) return // fenêtre fermée entre-temps
  zone.innerHTML = html
  zone.querySelector('[data-proposer]')?.addEventListener('click', () => rejectRequest(url, d, `Effectif minimal non respecté. Dates possibles : ${periode}.`))
}

function rejectRequest(url, d, motif = '') {
  ouvrirFormulaire({
    titre: 'Refuser la demande',
    corps: `<p class="text-sm text-muted">Saisissez le motif du refus pour la demande de <strong>${esc(d.employeNom)}</strong>. Ce motif est obligatoire et lui sera communiqué.</p>${field('Motif du refus (obligatoire)', input(`name="motif" required maxlength="500" autofocus value="${esc(motif)}" placeholder="Ex. : effectif minimal insuffisant sur la période"`))}`,
    bouton: 'Confirmer le refus',
    danger: true,
    envoyer: (data) => api('POST', `${url}/${d.id}/refuser`, { motif: data.get('motif') }),
    succes: 'Demande refusée',
    apres: apresDecision,
  })
}

export function calendarPage(personal = false) {
  const { db, me } = store
  if (!calendarState.teamId) calendarState.teamId = (me.role === 'hr' ? [...db.teams].sort((a, b) => members(db, b.id).length - members(db, a.id).length)[0]?.id : me.teamId) || ''
  const team = teamOf(db, calendarState.teamId)
  if (!team) return { html: alertBox('Aucune équipe disponible.', 'blue') }
  const { first, last } = monthDays(calendarState.ym)
  const start = addDays(first, -dow(first))
  const cells = []
  for (let day = start; day <= last || cells.length % 7; day = addDays(day, 1)) cells.push(day)
  const reqsOn = (day) => db.reqs.filter((request) => {
    const visible = personal ? ['approved', 'pending', 'rejected'].includes(request.status) : request.status === 'approved' || (calendarState.showPending && request.status === 'pending')
    return visible && (personal ? request.userId === me.id : userOf(db, request.userId)?.teamId === calendarState.teamId) && request.start <= day && day <= request.end
  })
  const eventStyle = (request, owner) => {
    if (request.status === 'pending') return 'border border-dashed border-amber-500 bg-amber-50 text-amber-900'
    if (request.status === 'rejected') return 'bg-rose-100 text-rose-800'
    if (SENSITIVE.includes(request.type) && !canSeeMotive(me, request, owner)) return 'bg-slate-200 text-slate-700 font-medium'
    if (request.type === 'sick') return 'bg-purple-600 text-white font-medium shadow-xs'
    if (request.type === 'birth') return 'bg-sky-600 text-white font-medium shadow-xs'
    if (request.type === 'death') return 'bg-amber-700 text-white font-medium shadow-xs'
    return 'bg-brand-600 text-white font-medium shadow-xs'
  }
  const cellsHtml = cells.map((day) => {
    const list = reqsOn(day); const holiday = db.holidays.find((item) => item.date === day); const out = day < first || day > last
    const present = members(db, calendarState.teamId).length - new Set(list.filter((item) => item.status === 'approved').map((item) => item.userId)).size
    const low = isWorking(day, db.holidays) && present < team.minStaff && !out
    return `<div class="min-h-[104px] cursor-pointer border-b border-r border-line p-1.5 hover:bg-slate-50 ${out ? 'opacity-40' : ''} ${dow(day) >= 5 ? 'bg-slate-50/80' : ''} ${holiday ? 'bg-sky-50' : ''}" data-calendar-day="${day}"><div class="flex items-center justify-between"><span class="text-xs font-semibold ${day === todayStr() ? 'rounded-full bg-brand-700 px-1.5 text-white' : ''}">${Number(day.slice(8))}</span>${low && me.role !== 'employee' ? `<span class="rounded bg-rose-50 px-1 text-[10px] font-semibold text-rose-700">${present}/${team.minStaff}</span>` : ''}</div>${holiday ? `<p class="mt-0.5 truncate text-[10px] font-medium text-sky-800">${esc(holiday.label)}</p>` : ''}<div class="mt-1 space-y-0.5">${list.slice(0, 3).map((request) => { const owner = userOf(db, request.userId); return `<button data-request-detail="${request.id}" class="block w-full cursor-pointer truncate rounded px-1.5 py-0.5 text-left text-[11px] ${eventStyle(request, owner)}">${personal ? esc(typeLabel(me, request, owner)) : `${esc(owner?.name)} · ${esc(typeLabel(me, request, owner).replace('Congé ', ''))}`}</button>` }).join('')}</div></div>`
  }).join('')
  const teamSelect = !personal ? select(db.teams.map((item) => option(item.id, item.name, calendarState.teamId === item.id)).join(''), 'name="calendarTeam"') : ''
  return {
    html: `${pageHeader(personal ? 'Mon calendrier' : "Calendrier de l'équipe", personal ? 'Vos demandes en attente, approuvées et refusées.' : 'Absences approuvées et en attente, jours fériés signalés.', `${teamSelect}${button('Exporter .ics', { variant: 'secondary', attrs: 'data-export-ics', iconName: 'download' })}`)}${card(`<div class="flex flex-wrap items-center justify-between gap-3 border-b border-line p-4"><div class="flex items-center gap-2">${button('', { variant: 'secondary', size: 'sm', iconName: 'chevronLeft', attrs: 'data-month-shift="-1" aria-label="Mois précédent"' })}<h2 class="w-44 text-center font-bold capitalize">${esc(monthLabel(calendarState.ym))}</h2>${button('', { variant: 'secondary', size: 'sm', iconName: 'chevronRight', attrs: 'data-month-shift="1" aria-label="Mois suivant"' })}</div><div class="flex flex-wrap items-center gap-4 text-xs text-muted">${!personal ? `<label class="flex items-center gap-1.5"><input name="showPending" type="checkbox" ${calendarState.showPending ? 'checked' : ''}> Afficher les demandes en attente</label>` : ''}<span class="flex items-center gap-1.5"><span class="size-2 rounded-full bg-brand-600"></span>Congé payé</span><span class="flex items-center gap-1.5"><span class="size-2 rounded-full bg-purple-600"></span>Maladie</span><span class="flex items-center gap-1.5"><span class="size-2 rounded-full bg-amber-500"></span>En attente</span><span class="flex items-center gap-1.5"><span class="size-2 rounded-full bg-sky-500"></span>Férié</span></div></div><div class="overflow-x-auto"><div class="min-w-[720px]"><div class="grid grid-cols-7 border-b border-line bg-slate-50 text-center text-xs font-medium text-muted">${['Lun', 'Mar', 'Mer', 'Jeu', 'Ven', 'Sam', 'Dim'].map((day) => `<div class="py-2">${day}</div>`).join('')}</div><div class="grid grid-cols-7">${cellsHtml}</div></div></div>`, '', false)}`,
    mount(root) {
      root.querySelectorAll('[data-month-shift]').forEach((node) => node.addEventListener('click', () => { const [year, month] = calendarState.ym.split('-').map(Number); calendarState.ym = new Date(Date.UTC(year, month - 1 + Number(node.dataset.monthShift), 1)).toISOString().slice(0, 7); window.dispatchEvent(new Event('app:render')) }))
      root.querySelector('[name=calendarTeam]')?.addEventListener('change', (event) => { calendarState.teamId = event.target.value; window.dispatchEvent(new Event('app:render')) })
      root.querySelector('[name=showPending]')?.addEventListener('change', (event) => { calendarState.showPending = event.target.checked; window.dispatchEvent(new Event('app:render')) })
      root.querySelector('[data-export-ics]').addEventListener('click', () => exportIcs(personal))
      root.querySelectorAll('[data-calendar-day]').forEach((node) => node.addEventListener('click', (event) => { if (event.target.closest('[data-request-detail]')) return; openDay(node.dataset.calendarDay, reqsOn(node.dataset.calendarDay), team) }))
    },
  }
}

function exportIcs(personal) {
  // Calendrier d'équipe : fichier produit par le serveur, sans motif confidentiel (RG-04).
  if (!personal) { location.href = `/api/calendar/export.ics?teamId=${calendarState.teamId}`; return }
  const { db, me } = store
  const list = db.reqs.filter((request) => request.status === 'approved' && request.userId === me.id)
  const clean = (value) => value.replace(/[-:]/g, '')
  const events = list.map((request) => { const owner = userOf(db, request.userId); const sensitive = NEEDS_PROOF.includes(request.type); return `BEGIN:VEVENT\r\nUID:${request.id}@presence\r\nDTSTART;VALUE=DATE:${clean(request.start)}\r\nDTEND;VALUE=DATE:${clean(addDays(request.end, 1))}\r\nSUMMARY:${owner?.name} — ${sensitive ? 'Absent' : TYPE_LABEL[request.type]}\r\nEND:VEVENT` }).join('\r\n')
  const blob = new Blob([`BEGIN:VCALENDAR\r\nVERSION:2.0\r\nPRODID:-//Presence//FR\r\n${events}\r\nEND:VCALENDAR`], { type: 'text/calendar' })
  const link = document.createElement('a'); link.href = URL.createObjectURL(blob); link.download = `absences-${calendarState.ym}.ics`; link.click(); URL.revokeObjectURL(link.href)
}

function openDay(day, requests, team) {
  const holiday = store.db.holidays.find((item) => item.date === day)
  showModal({ title: fmtLong(day), body: `${holiday ? alertBox('Jour férié, non décompté.', 'blue', holiday.label) : ''}<ul class="mt-3 divide-y divide-line text-sm">${members(store.db, team.id).map((user) => { const request = requests.find((item) => item.userId === user.id); return `<li class="flex items-center justify-between py-2"><span class="flex items-center gap-2">${avatar(user.name, 24)}${esc(user.name)}</span>${request ? badge(`${esc(typeLabel(store.me, request, user))}${request.status === 'pending' ? ' (attente)' : ''}`, request.status === 'approved' ? 'green' : 'amber') : badge('Présent')}</li>` }).join('')}</ul>` })
}

export { openRequestDetail }
