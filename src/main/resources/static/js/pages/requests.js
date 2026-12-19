import {
  MAX_PAID_CONSECUTIVE, NEEDS_PROOF, NOTICE_DAYS, ROLE_LABEL, TYPE_LABEL, addDays, canDecideRequest,
  coverageIssues, dow, fmt, fmtLong, fmtRange, isWorking, members, monthDays, monthLabel, suggestAlternatives,
  teamOf, todayStr, userOf, validateEntry, workingDays,
} from '../core.js'
import { store } from '../store.js'
import {
  alertBox, avatar, badge, button, card, esc, field, icon, input, option, pageHeader, select, showModal, toast,
} from '../ui.js'
import { API_TYPE, ecrire, lireBdd, recharger } from '../bdd.js'
import { isMasked, openRequestDetail, requestsTable, typeLabel } from '../common.js'

const calendarState = { ym: '2027-07', teamId: '', showPending: true }
const approvalsState = { tab: 'todo', employee: '', type: '', from: '', to: '' }

export function newRequestPage() {
  const { db, me, attente } = lireBdd()
  if (!db) return { html: attente }
  const isHr = me.role === 'hr'
  const employees = db.users.filter((user) => user.role !== 'hr')
  const employeeControl = isHr ? field('Employé', select(employees.map((user) => option(user.id, user.name)).join(''), 'name="userId"')) : `<input type="hidden" name="userId" value="${me.id}">`
  const typeOptions = Object.entries(TYPE_LABEL).map(([value, label]) => option(value, label)).join('')
  return {
    html: `${pageHeader(isHr ? 'Saisir une absence' : 'Nouvelle demande', "Les règles de gestion sont vérifiées à l'enregistrement. Seuls les jours ouvrés sont comptés.")}<div class="grid gap-6 lg:grid-cols-[1fr_340px]">${card(`<form id="request-form" class="space-y-5">${employeeControl}${field("Type d'absence", select(typeOptions, 'name="type"'))}<div class="grid gap-4 sm:grid-cols-2">${field('Date de début', input('name="start" type="date" required'))}${field('Date de fin', input('name="end" type="date" required'))}</div><div id="proof-fields" class="hidden rounded-lg border border-line bg-slate-50 p-4"><label class="flex cursor-pointer items-center gap-3 text-sm font-medium"><input name="proof" type="checkbox" class="size-4 accent-brand-700">Justificatif fourni</label><div class="mt-3">${field('Référence du justificatif', input('name="proofRef" disabled placeholder="certificat médical n° …"'), "Visible uniquement du manager de l'équipe et des RH.")}</div></div>${isHr ? `<label id="historical-field" class="flex cursor-pointer items-start gap-3 text-sm"><input name="historical" type="checkbox" class="mt-0.5 size-4 accent-brand-700"><span><span class="font-medium">Saisie historique approuvée</span><span class="block text-xs text-muted">Enregistre un congé déjà accordé, sans délai de prévenance ni décompte du solde.</span></span></label>` : ''}<div id="request-errors"></div><div class="flex justify-end gap-2 border-t border-line pt-4">${button('Annuler', { variant: 'secondary', attrs: `type="button" data-route="${isHr ? '/' : '/mine'}"` })}${button('Envoyer la demande', { attrs: 'type="submit" id="submit-request"' })}</div></form>`)}<aside class="space-y-4">${card(`<h2 class="font-bold">Récapitulatif</h2><div id="request-summary" class="mt-3 text-sm text-muted">Sélectionnez une période.</div>`)}<div id="request-preview"></div><div id="coverage-hint"></div>${card(`<h2 class="text-sm font-bold">Règles applicables</h2><ul class="mt-2 space-y-1.5 text-[13px] text-muted"><li>Congé payé : délai de ${NOTICE_DAYS} jours, ${MAX_PAID_CONSECUTIVE} jours ouvrés maximum, décompté du solde.</li><li>Maladie, naissance, décès : déclaration sans délai, justificatif obligatoire, puis validation.</li><li>Congé sans solde : sans décompte.</li></ul>`)}</aside></div>`,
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
        const errors = params.historical
          ? ["La saisie historique approuvée n'est pas encore enregistrée par le serveur."]
          : validateEntry(db, params)
        if (!errors.length) {
          const submit = root.querySelector('#submit-request')
          submit.disabled = true
          const erreur = await ecrire('/api/demandes', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
              employe: { id: Number(params.userId) },
              type: API_TYPE[params.type],
              dateDebut: params.start,
              dateFin: params.end,
              justificatifFourni: params.proof,
              referenceJustificatif: params.proofRef,
              motif: 'Demande saisie via formulaire web',
            }),
          })
          submit.disabled = false
          if (erreur) errors.push(erreur)
        }
        if (!errors.length) {
          toast({ tone: 'ok', title: 'Demande envoyée', text: 'Elle est enregistrée en base, en attente de validation.' })
          location.hash = isHr ? '/calendar' : '/mine'
        } else {
          root.querySelector('#request-errors').innerHTML = alertBox(`<ul class="list-disc pl-5">${errors.map((error) => `<li>${esc(error)}</li>`).join('')}</ul>`, 'red', 'Demande refusée à la saisie')
          toast({ tone: 'err', title: 'Demande refusée', text: errors[0] })
        }
      })
      update()
    },
  }
}

export function myRequestsPage() {
  const { db, me, attente } = lireBdd()
  if (!db) return { html: attente }
  const renderRows = (root) => {
    const status = root.querySelector('[name=status]').value
    const type = root.querySelector('[name=type]').value
    const period = root.querySelector('[name=period]').value
    const list = db.reqs.filter((request) => request.userId === me.id && (!status || request.status === status) && (!type || request.type === type) && (!period || request.start.startsWith(period) || request.end.startsWith(period)))
    const actions = (request) => request.status === 'pending'
      ? button('Annuler', { variant: 'danger', size: 'sm', attrs: `data-cancel="${request.id}"` })
      : ''
    root.querySelector('#my-requests-table').innerHTML = requestsTable(list, { showUser: false, actions, source: { db, me } })
    root.querySelectorAll('[data-cancel]').forEach((btn) => {
      btn.addEventListener('click', async (e) => {
        e.stopPropagation()
        const id = btn.dataset.cancel
        if (confirm('Voulez-vous vraiment annuler cette demande ?')) {
          const erreur = await ecrire(`/api/demandes/${id}/annuler`, { method: 'PATCH' })
          if (erreur) { toast({ tone: 'err', title: 'Annulation impossible', text: erreur }); return }
          toast({ tone: 'ok', title: 'Demande annulée', text: 'Aucun impact sur votre solde.' })
          recharger()
        }
      })
    })
  }
  return {
    html: `${pageHeader('Mes demandes', 'Historique de vos absences, statuts et durées.', button('Nouvelle demande', { attrs: 'data-route="/new"', iconName: 'plus' }))}${card(`<div class="grid gap-3 sm:grid-cols-3">${field('Statut', select([option('', 'Tous les statuts'), option('pending', 'En attente'), option('approved', 'Approuvées'), option('rejected', 'Refusées'), option('cancelled', 'Annulées')].join(''), 'name="status"'))}${field('Type', select(option('', 'Tous les types') + Object.entries(TYPE_LABEL).map(([value, label]) => option(value, label)).join(''), 'name="type"'))}${field('Mois', input('name="period" type="month"'))}</div>`, 'mb-4')}<div id="my-requests-table" class="rounded-xl border border-line bg-white"></div>`,
    mount(root) { root.querySelectorAll('select,input').forEach((control) => control.addEventListener('change', () => renderRows(root))); renderRows(root) },
  }
}

export function approvalsPage() {
  const { db, me } = store
  const isHr = me.role === 'hr'
  const scope = db.reqs.filter((request) => (isHr || userOf(db, request.userId)?.teamId === me.teamId) && (!approvalsState.employee || request.userId === approvalsState.employee) && (!approvalsState.type || request.type === approvalsState.type) && (!approvalsState.from || request.end >= approvalsState.from) && (!approvalsState.to || request.start <= approvalsState.to))
  const pending = scope.filter((request) => request.status === 'pending')
  const todo = pending.filter((request) => canDecideRequest(db, me, request))
  const list = approvalsState.tab === 'todo' ? todo : scope

  // Règle RG-09 : Détection des demandes risquant de faire passer l'équipe sous son effectif minimal
  const requestsWithQuorumIssues = todo.filter((r) => store.checkApprove(r.id).length > 0)
  const quorumBanner = requestsWithQuorumIssues.length > 0
    ? `<div class="mb-4">${alertBox(`${requestsWithQuorumIssues.length} demande(s) en attente entraîne(nt) un risque de rupture de l'effectif minimal (RG-09). Des avertissements sont signalés sur les demandes concernées.`, 'amber', 'Alerte Quorum / Effectif minimal d\'équipe')}</div>`
    : ''

  const actions = (request) => {
    const canDecide = canDecideRequest(db, me, request)
    const issues = request.status === 'pending' ? store.checkApprove(request.id) : []
    const hasQuorumRisk = issues.length > 0
    return `<div class="flex items-center gap-2">
      ${hasQuorumRisk ? `<span class="inline-flex items-center gap-1 rounded-md bg-amber-50 px-2 py-1 text-xs font-semibold text-amber-700 ring-1 ring-inset ring-amber-600/20" title="Cette demande fait passer l'équipe sous son effectif minimal">${icon('alert', 13)} Sous-effectif (${issues.length} j)</span>` : ''}
      ${request.status === 'pending' ? canDecide ? `${button('Approuver', { size: 'sm', attrs: `data-approve="${request.id}"`, iconName: 'check' })}${button('Refuser', { variant: 'danger', size: 'sm', attrs: `data-reject="${request.id}"` })}` : `<span class="self-center text-xs text-muted">${userOf(db, request.userId)?.role === 'manager' ? 'Traitée par les RH' : 'Traitée par le manager'}</span>` : ''}
      ${isHr && request.status !== 'approved' ? button('', { variant: 'ghost', size: 'sm', attrs: `data-edit-request="${request.id}" aria-label="Modifier"`, iconName: 'edit' }) : ''}
      ${isHr ? button('', { variant: 'ghost', size: 'sm', attrs: `data-delete-request="${request.id}" aria-label="Supprimer"`, iconName: 'trash' }) : ''}
    </div>`
  }
  const employees = db.users.filter((user) => user.role !== 'hr' && (isHr || user.teamId === me.teamId))
  return {
    html: `${pageHeader(isHr ? 'Demandes' : 'Demandes à valider', isHr ? 'Vous validez toutes les demandes des managers. Les demandes des employés sont traitées par leur manager.' : 'Vous validez toutes les demandes des employés de votre équipe.')}<div class="mb-4 inline-flex rounded-lg border border-line bg-white p-1 text-sm"><button data-tab="todo" class="cursor-pointer rounded-md px-3 py-1.5 font-medium ${approvalsState.tab === 'todo' ? 'bg-brand-700 text-white' : 'text-muted'}">À traiter (${todo.length})</button><button data-tab="all" class="cursor-pointer rounded-md px-3 py-1.5 font-medium ${approvalsState.tab === 'all' ? 'bg-brand-700 text-white' : 'text-muted'}">Toutes les demandes</button></div>${card(`<div class="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">${field('Employé', select(option('', 'Tous les employés') + employees.map((user) => option(user.id, user.name, approvalsState.employee === user.id)).join(''), 'name="employee"'))}${field('Type', select(option('', 'Tous les types') + Object.entries(TYPE_LABEL).map(([value, label]) => option(value, label, approvalsState.type === value)).join(''), 'name="type"'))}${field('Du', input(`name="from" type="date" value="${approvalsState.from}"`))}${field('Au', input(`name="to" type="date" value="${approvalsState.to}"`))}</div>`, 'mb-4')}${quorumBanner}${!isHr && pending.some((request) => request.userId === me.id) ? `<div class="mb-4">${alertBox('Votre propre demande ne peut pas être validée par vous : elle est transmise aux RH.', 'blue')}</div>` : ''}${card(requestsTable(list, { actions }), '', false)}`,
    mount(root) {
      root.querySelectorAll('[data-tab]').forEach((node) => node.addEventListener('click', () => { approvalsState.tab = node.dataset.tab; window.dispatchEvent(new Event('app:render')) }))
      root.querySelectorAll('[name=employee],[name=type],[name=from],[name=to]').forEach((node) => node.addEventListener('change', () => { approvalsState[node.name] = node.value; window.dispatchEvent(new Event('app:render')) }))
      root.querySelectorAll('[data-approve]').forEach((node) => node.addEventListener('click', () => approveRequest(node.dataset.approve)))
      root.querySelectorAll('[data-reject]').forEach((node) => node.addEventListener('click', () => rejectRequest(node.dataset.reject)))
      root.querySelectorAll('[data-delete-request]').forEach((node) => node.addEventListener('click', () => { if (confirm('Supprimer définitivement cette demande ?')) { store.removeReq(node.dataset.deleteRequest); toast({ tone: 'ok', title: 'Demande supprimée' }) } }))
      root.querySelectorAll('[data-edit-request]').forEach((node) => node.addEventListener('click', () => editRequest(node.dataset.editRequest)))
    },
  }
}

function approveRequest(id) {
  const request = store.db.reqs.find((item) => item.id === id)
  const issues = store.checkApprove(id)
  if (!issues.length) { store.approve(id); toast({ tone: 'ok', title: 'Demande approuvée', text: `${userOf(store.db, request.userId)?.name} a été notifié(e).` }); return }
  const alternatives = suggestAlternatives(store.db, request)
  showModal({
    title: 'Alerte Quorum : Effectif minimal non respecté (RG-09)',
    wide: true,
    body: `${alertBox(`Cette approbation fait passer l'équipe sous son effectif minimal (${issues.length} jour(s) critique(s)). Confirmer l'approbation ?`, 'amber', `Attention : Risque de sous-effectif pour ${userOf(store.db, request.userId)?.name}`)}<div class="mt-4"><p class="text-xs font-semibold uppercase tracking-wider text-muted mb-2">Jours critiques identifiés</p><ul class="divide-y divide-line rounded-lg border border-line text-sm bg-amber-50/30">${issues.map((day) => `<li class="flex items-center justify-between px-4 py-2.5"><span class="font-medium capitalize text-slate-800">${esc(fmtLong(day.date))}</span>${badge(`${day.present} présent(s) sur ${day.min} requis`, 'red')}</li>`).join('')}</ul></div><div class="mt-4 rounded-lg border border-brand-200 bg-brand-50 p-4"><p class="font-semibold text-brand-800 flex items-center gap-1.5">${icon('wand', 16)} Dates alternatives suggérées (RG-10)</p><p class="text-xs text-brand-700 mb-2">Même durée en jours ouvrés garantissant l'effectif minimal :</p><div id="zone-dates-alternatives"><p class="text-sm text-muted">Recherche en cours...</p></div></div>`,
    footer: `${button('Revenir', { variant: 'secondary', attrs: 'data-modal-cancel' })}${button("Confirmer l'approbation malgré le sous-effectif", { attrs: 'data-confirm-approve' })}`,
    onOpen(root, close) {
      root.querySelector('[data-modal-cancel]').addEventListener('click', close)
      root.querySelector('[data-confirm-approve]').addEventListener('click', () => { store.approve(id); toast({ tone: 'ok', title: 'Demande approuvée après confirmation', text: "L'approbation avec dérogation d'effectif a été enregistrée." }); close() })
      chargerDatesAlternatives(id, request).then(() => {
        const btn = root.querySelector('[data-choisir-alternative]')
        if (btn) {
          btn.addEventListener('click', () => {
            const newStart = btn.dataset.debut
            const newEnd = btn.dataset.fin
            store.commit((db) => ({
              ...db,
              reqs: db.reqs.map((r) => (r.id === id ? { ...r, start: newStart, end: newEnd } : r)),
            }))
            toast({ tone: 'ok', title: 'Période alternative choisie', text: `Nouvelle période appliquée : du ${newStart} au ${newEnd}` })
            close()
          })
        }
      })
    },
  })
}

function rejectRequest(id) {
  const request = store.db.reqs.find((item) => item.id === id)
  const owner = userOf(store.db, request?.userId)
  showModal({
    title: 'Refuser la demande',
    body: `<div class="space-y-3"><p class="text-sm text-muted">Saisissez le motif du refus pour la demande de <strong>${esc(owner?.name || 'l\'employé')}</strong>. Conformément à la règle <strong>RG-04</strong>, ce motif est obligatoire et lui sera notifié.</p>${field("Motif du refus (obligatoire)", input('name="reason" autofocus placeholder="Ex. : effectif minimal insuffisant sur la période"'))}<p id="reject-error-msg" class="text-xs text-rose-600 hidden font-medium">⚠️ Le motif du refus est obligatoire.</p></div>`,
    footer: `${button('Annuler', { variant: 'secondary', attrs: 'data-modal-cancel' })}${button('Confirmer le refus', { variant: 'danger', attrs: 'data-confirm-reject' })}`,
    onOpen(root, close) {
      root.querySelector('[data-modal-cancel]').addEventListener('click', close)
      root.querySelector('[data-confirm-reject]').addEventListener('click', () => {
        const inputElem = root.querySelector('[name=reason]')
        const reason = inputElem ? inputElem.value.trim() : ''
        const errorElem = root.querySelector('#reject-error-msg')
        if (!reason) {
          if (errorElem) errorElem.classList.remove('hidden')
          if (inputElem) {
            inputElem.classList.add('border-rose-500')
            inputElem.focus()
          }
          return
        }
        store.reject(id, reason)
        toast({ tone: 'ok', title: 'Demande refusée', text: 'Le motif a été enregistré et notifié au collaborateur.' })
        close()
      })
    },
  })
}
async function chargerDatesAlternatives(demandeId, request) {
  const zone = document.getElementById('zone-dates-alternatives')
  if (!zone) return

  try {
    const res = await fetch(`/api/demandes/${demandeId}/dates-alternatives`)
    if (res.ok) {
      const data = await res.json()
      if (data.disponible) {
        zone.innerHTML = `
          <p class="font-medium text-brand-900">• Du ${esc(data.dateDebut)} au ${esc(data.dateFin)}</p>
          <button type="button" class="mt-2 rounded-md bg-brand-600 px-3 py-1.5 text-xs font-semibold text-white"
                  data-choisir-alternative data-debut="${esc(data.dateDebut)}" data-fin="${esc(data.dateFin)}">
            Choisir cette période
          </button>`
        return
      }
      if (data.message) {
        zone.innerHTML = `<p class="text-sm text-muted">${esc(data.message)}</p>`
        return
      }
    }
  } catch (e) {
    // Fallback local si l'API n'est pas joignable ou ID local
  }

  const alts = request ? suggestAlternatives(store.db, request) : []
  if (alts.length) {
    const first = alts[0]
    zone.innerHTML = `
      <p class="font-medium text-brand-900">• ${esc(fmtRange(first.start, first.end))} <span class="text-xs text-muted">(${first.shift > 0 ? '+' : ''}${first.shift} j)</span></p>
      <button type="button" class="mt-2 rounded-md bg-brand-600 px-3 py-1.5 text-xs font-semibold text-white"
              data-choisir-alternative data-debut="${esc(first.start)}" data-fin="${esc(first.end)}">
        Choisir cette période
      </button>`
  } else {
    zone.innerHTML = `<p class="text-sm text-muted">Aucune période alternative disponible.</p>`
  }
}
function editRequest(id) {
  const request = store.db.reqs.find((item) => item.id === id)
  showModal({
    title: 'Modifier la demande',
    body: `<form id="edit-request" class="space-y-4">${alertBox('Une demande approuvée doit être annulée avant modification.', 'blue')}${field("Type d'absence", select(Object.entries(TYPE_LABEL).map(([value, label]) => option(value, label, request.type === value)).join(''), 'name="type"'))}<div class="grid grid-cols-2 gap-3">${field('Date de début', input(`name="start" type="date" required value="${request.start}"`))}${field('Date de fin', input(`name="end" type="date" required value="${request.end}"`))}</div>${NEEDS_PROOF.includes(request.type) ? field('Référence du justificatif', input(`name="proofRef" required value="${esc(request.proofRef || '')}"`)) : ''}</form>`,
    footer: `${button('Annuler', { variant: 'secondary', attrs: 'data-modal-cancel' })}${button('Enregistrer', { attrs: 'form="edit-request" type="submit"' })}`,
    onOpen(root, close) {
      root.querySelector('[data-modal-cancel]').addEventListener('click', close)
      root.querySelector('#edit-request').addEventListener('submit', (event) => {
        event.preventDefault(); const data = new FormData(event.currentTarget)
        store.updateReq(id, { type: data.get('type'), start: data.get('start'), end: data.get('end'), proofRef: data.get('proofRef') || request.proofRef })
        toast({ tone: 'ok', title: 'Demande modifiée' }); close()
      })
    },
  })
}

export function calendarPage(personal = false) {
  const { db, me, attente } = lireBdd()
  if (!db) return { html: attente }
  if (!teamOf(db, calendarState.teamId)) calendarState.teamId = me.teamId || db.teams[0]?.id || ''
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
    if (isMasked(me, request, owner)) return 'bg-slate-200 text-slate-700 font-medium'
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
      root.querySelector('[data-export-ics]').addEventListener('click', () => exportIcs(personal, db, me))
      root.querySelectorAll('[data-calendar-day]').forEach((node) => node.addEventListener('click', (event) => { if (event.target.closest('[data-request-detail]')) return; openDay(node.dataset.calendarDay, reqsOn(node.dataset.calendarDay), team, db, me) }))
    },
  }
}

function exportIcs(personal, db, me) {
  const link = document.createElement('a')
  if (!personal) { // même fichier que /fullcalendar, généré par le serveur
    link.href = `/api/calendar/export.ics?teamId=${calendarState.teamId}`; link.download = 'absences.ics'; link.click()
    return
  }
  const list = db.reqs.filter((request) => request.status === 'approved' && request.userId === me.id)
  const clean = (value) => value.replace(/[-:]/g, '')
  const events = list.map((request) => { const owner = userOf(db, request.userId); const sensitive = NEEDS_PROOF.includes(request.type); return `BEGIN:VEVENT\r\nUID:${request.id}@presence\r\nDTSTART;VALUE=DATE:${clean(request.start)}\r\nDTEND;VALUE=DATE:${clean(addDays(request.end, 1))}\r\nSUMMARY:${owner?.name} — ${sensitive ? 'Absent' : TYPE_LABEL[request.type]}\r\nEND:VEVENT` }).join('\r\n')
  const blob = new Blob([`BEGIN:VCALENDAR\r\nVERSION:2.0\r\nPRODID:-//Presence//FR\r\n${events}\r\nEND:VCALENDAR`], { type: 'text/calendar' })
  link.href = URL.createObjectURL(blob); link.download = `absences-${calendarState.ym}.ics`; link.click(); URL.revokeObjectURL(link.href)
}

function openDay(day, requests, team, db, me) {
  const holiday = db.holidays.find((item) => item.date === day)
  showModal({ title: fmtLong(day), body: `${holiday ? alertBox('Jour férié, non décompté.', 'blue', holiday.label) : ''}<ul class="mt-3 divide-y divide-line text-sm">${members(db, team.id).map((user) => { const request = requests.find((item) => item.userId === user.id); return `<li class="flex items-center justify-between py-2"><span class="flex items-center gap-2">${avatar(user.name, 24)}${esc(user.name)}</span>${request ? badge(`${esc(typeLabel(me, request, user))}${request.status === 'pending' ? ' (attente)' : ''}`, request.status === 'approved' ? 'green' : 'amber') : badge('Présent')}</li>` }).join('')}</ul>` })
}

export { openRequestDetail }
