import { ROLE_LABEL, SENSITIVE, TYPE_LABEL, fmtRange, fmtTime, suggestAlternatives, teamOf, userOf } from './core.js'
import { alertBox, avatar, badge, button, esc, showModal, statusBadge, table, td, toast } from './ui.js'
import { store } from './store.js'
import { demandeBdd, ecrire, lireBdd, recharger } from './bdd.js'

export const canSeeMotive = (me, request, owner) => me.role === 'hr' || me.id === request.userId || (me.role === 'manager' && owner?.teamId === me.teamId)
export const canSeeProof = (me, owner) => me.role === 'hr' || (me.role === 'manager' && owner?.teamId === me.teamId && owner.id !== me.id)
// 'absent' : motif déjà masqué par le serveur
export const isMasked = (me, request, owner) => request.type === 'absent' || (SENSITIVE.includes(request.type) && !canSeeMotive(me, request, owner))
export const typeLabel = (me, request, owner) => isMasked(me, request, owner) ? 'Absent' : TYPE_LABEL[request.type]
export const typeBadge = (type) => badge(esc(TYPE_LABEL[type]), { paid: 'brand', unpaid: 'slate', sick: 'red', birth: 'blue', death: 'amber' }[type])

export function requestsTable(list, { showUser = true, actions = () => '', source = store } = {}) {
  const { db, me } = source
  const rows = [...list].sort((a, b) => b.createdAt - a.createdAt).map((request) => {
    const owner = userOf(db, request.userId)
    const type = isMasked(me, request, owner) ? badge('Absent') : typeBadge(request.type)
    return `<tr class="hover:bg-slate-50/70">${showUser ? td(`<span class="flex items-center gap-2 font-medium">${avatar(owner?.name, 24)}${esc(owner?.name)}</span>`) : ''}${td(type)}${td(esc(fmtRange(request.start, request.end)), 'whitespace-nowrap')}${td(request.days)}${td(statusBadge(request.status))}${td(`<div class="flex justify-end gap-2">${actions(request)}${button('Détail', { variant: 'secondary', size: 'sm', attrs: `data-request-detail="${request.id}"` })}</div>`, 'text-right')}</tr>`
  }).join('')
  return table([...(showUser ? ['Employé'] : []), 'Type', 'Période', 'Jours', 'Statut', ''], rows, 'Aucune demande.')
}

export function openRequestDetail(id) {
  const reelle = demandeBdd(id)
  const { db, me } = reelle ? lireBdd() : store
  const request = reelle || db.reqs.find((item) => item.id === id)
  if (!request || !me) return
  const owner = userOf(db, request.userId)
  const team = teamOf(db, owner?.teamId || null)
  const sensitive = isMasked(me, request, owner)
  const rows = [
    ['Employé', `<span class="flex items-center gap-2">${avatar(owner?.name, 22)}${esc(owner?.name)} <span class="text-muted">· ${esc(team?.name || 'Sans équipe')}</span></span>`],
    ['Type', sensitive ? badge('Absent') : typeBadge(request.type)],
    ['Période', esc(fmtRange(request.start, request.end))],
    ['Durée', `${request.days} jour${request.days > 1 ? 's' : ''} ouvré${request.days > 1 ? 's' : ''}`],
    ['Décompte du solde', request.type === 'paid' ? `${request.days} jour(s) sur le solde` : 'Aucun'],
    ['Statut', statusBadge(request.status)],
    ['Déposée le', esc(fmtTime(request.createdAt))],
  ]
  if (request.decidedBy && request.decidedBy !== request.userId) rows.push(['Décision', esc(userOf(db, request.decidedBy)?.name || '—')])
  if (!reelle && !sensitive && SENSITIVE.includes(request.type)) rows.push(['Justificatif', canSeeProof(me, owner) ? esc(request.proofRef || '—') : '<span class="text-muted">Réservé au manager de l’équipe et aux RH</span>'])
  const alternatives = request.status === 'pending' || request.conflicts?.some((conflict) => /effectif/i.test(conflict)) ? suggestAlternatives(db, request) : []
  const body = `<dl class="grid gap-x-6 gap-y-3 text-sm sm:grid-cols-[150px_1fr]">${rows.map(([key, value]) => `<div class="contents"><dt class="text-muted">${esc(key)}</dt><dd>${value}</dd></div>`).join('')}</dl>${request.reason ? `<div class="mt-4">${alertBox(esc(request.reason), 'red', 'Motif du refus')}</div>` : ''}${request.conflicts && request.status !== 'rejected' ? `<div class="mt-4">${alertBox(esc(request.conflicts.join(' ')), 'amber', 'Conflit signalé')}</div>` : ''}${alternatives.length ? `<div class="mt-4 rounded-lg border border-brand-200 bg-brand-50 p-4"><p class="text-sm font-semibold text-brand-800">Dates alternatives proposées</p><p class="mb-2 text-xs text-brand-800/80">Même durée, couverture minimale respectée.</p><ul class="space-y-1 text-sm">${alternatives.map((item) => `<li>${esc(fmtRange(item.start, item.end))} <span class="text-muted">(${item.shift > 0 ? '+' : ''}${item.shift} j)</span></li>`).join('')}</ul></div>` : ''}`
  const mine = me.id === request.userId
  const cancellable = mine && ['pending', 'approved'].includes(request.status)
  showModal({
    title: 'Détail de la demande',
    body,
    wide: true,
    footer: `${cancellable ? button('Annuler la demande', { variant: 'danger', attrs: 'data-cancel-request' }) : ''}${button('Fermer', { variant: 'secondary', attrs: 'data-modal-close-footer' })}`,
    onOpen(root, close) {
      root.querySelector('[data-modal-close-footer]').addEventListener('click', close)
      root.querySelector('[data-cancel-request]')?.addEventListener('click', async () => {
        const refund = request.type === 'paid' && request.status === 'approved'
        if (reelle) {
          const erreur = await ecrire(`/api/demandes/${request.id}/annuler`, { method: 'PATCH' })
          if (erreur) { toast({ tone: 'err', title: 'Annulation impossible', text: erreur }); return }
          recharger()
        } else store.cancel(request.id)
        toast({ tone: 'ok', title: 'Demande annulée', text: refund ? 'Le solde a été recrédité.' : 'Aucun impact sur votre solde.' })
        close()
      })
    },
  })
}

export { ROLE_LABEL }
