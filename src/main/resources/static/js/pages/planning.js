import { TYPE_LABEL, addDays, dow, fmtRange, fmtTime, members, monthLabel, optimize, teamOf, userOf } from '../core.js'
import { store } from '../store.js'
import { alertBox, avatar, badge, balanceGauge, button, card, esc, field, input, option, pageHeader, select, stat, table, td, toast } from '../ui.js'
import { barChart, compareChart, donutChart, lineChart } from '../charts.js'

const optimizationState = { from: '2027-08-16', to: '2027-08-20', plan: null, emptyMsg: '', running: false, applying: false, done: false }
const statsState = { ym: '2027-07', teamId: '', type: 'all', key: '', data: null, error: '', equipes: [] }

function resolveTeamId(team) {
  const numeric = Number(team?.id)
  return Number.isFinite(numeric) && numeric > 0 ? numeric : 1
}

function mapApiItem(db, item) {
  const localUser = db.users.find((u) =>
    item.employeNom && item.employeNom.toLowerCase().includes(u.name.toLowerCase())
  )
  const localReq = localUser && db.reqs.find((r) =>
    r.userId === localUser.id && r.status === 'pending' && r.start === item.dateDebut && r.end === item.dateFin
  )
  return {
    demandeId: item.demandeId,
    employeNom: item.employeNom,
    days: item.joursOuvres,
    score: item.score,
    rotation: item.rotation,
    value: item.valeur,
    granted: item.granted,
    why: item.motifRefus || '',
    req: localReq || {
      id: item.demandeId,
      userId: localUser?.id,
      days: item.joursOuvres,
      start: item.dateDebut,
      end: item.dateFin,
    },
  }
}

export function optimizationPage() {
  const { db, me } = store
  const team = teamOf(db, me.teamId)
  if (!team) return { html: alertBox('Aucune équipe associée.') }
  const pending = db.reqs.filter((request) => request.status === 'pending' && request.type === 'paid' && userOf(db, request.userId)?.role === 'employee' && userOf(db, request.userId)?.teamId === team.id && request.start <= optimizationState.to && optimizationState.from <= request.end)
  const pendingRows = [...pending].sort((a, b) => a.createdAt - b.createdAt).map((request) => `<tr>${td(esc(userOf(db, request.userId)?.name), 'font-medium')}${td(esc(fmtRange(request.start, request.end)))}${td(request.days)}${td(esc(fmtTime(request.createdAt)))}</tr>`).join('')
  let result = ''
  if (optimizationState.running) result = `<div class="mt-6">${alertBox("Évaluation des priorités, des soldes et de la couverture quotidienne de l'équipe…", 'blue', 'Optimisation en cours')}</div>`
  else if (!optimizationState.plan) result = `${optimizationState.emptyMsg ? `<div class="mt-6">${alertBox(esc(optimizationState.emptyMsg), 'amber', 'Aucune demande en attente')}</div>` : ''}${card(`<h2 class="px-5 pt-5 font-bold">Demandes concurrentes sur la période</h2>${table(['Employé', 'Période', 'Jours', 'Déposée le'], pendingRows, 'Aucune demande locale en attente sur cette période (cliquez sur « Lancer l\'optimisation » pour interroger la base).')}`, 'mt-6', false)}`
  else {
    const plan = optimizationState.plan
    const block = (title, subtitle, items, highlight) => card(`<div class="px-5 pt-5"><h2 class="font-bold">${esc(title)}</h2><p class="text-xs text-muted">${esc(subtitle)}</p></div>${table(['Employé', 'Score', 'Valeur', 'Décision'], items.map((item) => `<tr>${td(`<span class="font-medium">${esc(item.employeNom || userOf(db, item.req?.userId)?.name)}</span><span class="block text-xs text-muted">${item.days ?? item.req?.days} j · ${item.rotation ? 'rotation +5' : 'pas de rotation'}</span>`)}${td(item.score)}${td(item.value)}${td(item.granted ? badge('Accordée', 'green') : `${badge('Refusée', 'red')}<span class="mt-0.5 block text-xs text-muted">${esc(item.why)}</span>`)}</tr>`).join(''))}`, highlight ? 'ring-2 ring-brand-500/30' : '', false)
    result = `<div class="mt-6 space-y-6"><div class="grid gap-4 md:grid-cols-3">${stat('Valeur de la planification optimisée', plan.value, `${plan.items.filter((item) => item.granted).length} demande(s) accordée(s)`)}${stat("Traitement par ordre d'arrivée", plan.fifoValue, `${plan.fifo.filter((item) => item.granted).length} demande(s) accordée(s)`)}${stat('Gain', `${plan.value - plan.fifoValue >= 0 ? '+' : ''}${plan.value - plan.fifoValue}`, 'Valeur = Σ score × jours ouvrés accordés')}</div><div class="grid gap-6 xl:grid-cols-2">${block('Proposition optimisée', plan.method, plan.items, true)}${block("Comparaison : ordre d'arrivée", 'Première demande déposée, première servie', plan.fifo, false)}</div>${alertBox("La rotation vaut 1 si l'employé n'a eu aucun congé accordé le même mois l'an dernier. L'effectif minimal n'est jamais violé.", 'blue', 'Priorité = 5 × rotation + min(ancienneté, 10)')}<div class="flex justify-end gap-2">${button('Annuler', { variant: 'secondary', attrs: 'data-plan-cancel' })}${button(optimizationState.done ? 'Planification validée' : optimizationState.applying ? 'Validation…' : 'Valider la proposition', { attrs: `data-plan-apply ${optimizationState.done || optimizationState.applying ? 'disabled' : ''}` })}</div></div>`
  }
  const staffSummary = optimizationState.plan
    ? `${optimizationState.plan.items.length} demande(s) évaluée(s) · effectif minimal ${optimizationState.plan.minStaff ?? team.minStaff}/${optimizationState.plan.totalStaff ?? members(db, team.id).length}`
    : `${pending.length} demande(s) locale(s) · effectif minimal ${team.minStaff}/${members(db, team.id).length}`
  return {
    html: `${pageHeader('Planification optimisée', "En période de forte demande, accorde le maximum de demandes en respectant l'effectif minimal et l'équité entre employés.")}${card(`<div class="flex flex-wrap items-end gap-4">${field('Semaine du (lundi)', input(`name="from" type="date" value="${optimizationState.from}"`))}${field('Au', input(`name="to" type="date" value="${optimizationState.to}"`))}${button(optimizationState.running ? 'Calcul de la proposition…' : "Lancer l'optimisation", { attrs: `data-run-opt ${optimizationState.running ? 'disabled' : ''}`, iconName: 'wand' })}<p class="pb-2 text-sm text-muted">${staffSummary}</p></div>`)}${result}`,
    mount(root) {
      root.querySelector('[name=from]').addEventListener('change', (event) => { const monday = addDays(event.target.value, -dow(event.target.value)); optimizationState.from = monday; optimizationState.to = addDays(monday, 4); optimizationState.plan = null; optimizationState.emptyMsg = ''; optimizationState.done = false; window.dispatchEvent(new Event('app:render')) })
      root.querySelector('[name=to]').addEventListener('change', (event) => { optimizationState.to = event.target.value; optimizationState.plan = null; optimizationState.emptyMsg = ''; optimizationState.done = false; window.dispatchEvent(new Event('app:render')) })
      root.querySelector('[data-run-opt]')?.addEventListener('click', async () => {
        optimizationState.running = true
        optimizationState.done = false
        optimizationState.emptyMsg = ''
        window.dispatchEvent(new Event('app:render'))
        try {
          const response = await fetch('/api/optimisation/lancer', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
              teamId: resolveTeamId(team),
              dateDebut: optimizationState.from,
              dateFin: optimizationState.to,
            }),
          })
          if (!response.ok) throw new Error(`HTTP ${response.status}`)
          const apiPlan = await response.json()
          if (apiPlan.items && apiPlan.items.length > 0) {
            optimizationState.plan = {
              fromBackend: true,
              teamId: team.id,
              from: apiPlan.dateDebut,
              to: apiPlan.dateFin,
              totalStaff: apiPlan.effectifTotal,
              minStaff: apiPlan.effectifMinimal,
              items: apiPlan.items.map((it) => mapApiItem(store.db, it)),
              value: apiPlan.valeurOptimisee,
              fifo: (apiPlan.fifo || []).map((it) => mapApiItem(store.db, it)),
              fifoValue: apiPlan.valeurFifo,
              method: `${apiPlan.methode || 'Algorithme glouton'} (API Spring Boot)`,
            }
          } else if (pending.length > 0) {
            optimizationState.plan = optimize(store.db, team.id, optimizationState.from, optimizationState.to)
          } else {
            optimizationState.plan = null
            optimizationState.emptyMsg = `Aucune demande de congé payé EN_ATTENTE trouvée en base de données pour cette équipe entre le ${optimizationState.from} et le ${optimizationState.to}.`
            toast({ tone: 'info', title: 'Aucune demande concurrente', text: 'Aucune demande de congé payé en attente sur cette période.' })
          }
        } catch (err) {
          console.warn('Optimisation API fallback:', err)
          if (pending.length > 0) {
            optimizationState.plan = optimize(store.db, team.id, optimizationState.from, optimizationState.to)
          } else {
            optimizationState.plan = null
            toast({ tone: 'err', title: 'Erreur serveur', text: "Impossible d'exécuter l'optimisation côté serveur." })
          }
        } finally {
          optimizationState.running = false
          window.dispatchEvent(new Event('app:render'))
        }
      })
      root.querySelector('[data-plan-cancel]')?.addEventListener('click', () => { optimizationState.plan = null; optimizationState.done = false; window.dispatchEvent(new Event('app:render')) })
      root.querySelector('[data-plan-apply]')?.addEventListener('click', async () => {
        const plan = optimizationState.plan
        if (!plan || optimizationState.done || optimizationState.applying) return
        if (plan.fromBackend) {
          optimizationState.applying = true
          window.dispatchEvent(new Event('app:render'))
          try {
            const demandesAccordeesIds = plan.items.filter((item) => item.granted && item.demandeId).map((item) => item.demandeId)
            const demandesRefuseesIds = plan.items.filter((item) => !item.granted && item.demandeId).map((item) => item.demandeId)
            const response = await fetch('/api/optimisation/valider', {
              method: 'POST',
              headers: { 'Content-Type': 'application/json' },
              body: JSON.stringify({
                demandesAccordeesIds,
                demandesRefuseesIds,
                commentaire: 'Planification optimisée validée',
              }),
            })
            if (!response.ok) throw new Error(`HTTP ${response.status}`)
            const validation = await response.json()
            store.applyPlan(plan)
            optimizationState.done = true
            toast({ tone: 'ok', title: 'Planification validée', text: validation.message || 'Décisions enregistrées en base.' })
          } catch (err) {
            console.error('Validation API error:', err)
            toast({ tone: 'err', title: 'Erreur de validation', text: "Impossible d'enregistrer les décisions en base de données." })
          } finally {
            optimizationState.applying = false
            window.dispatchEvent(new Event('app:render'))
          }
        } else {
          store.applyPlan(plan)
          optimizationState.done = true
          window.dispatchEvent(new Event('app:render'))
          toast({ tone: 'ok', title: 'Planification appliquée', text: 'Les employés ont été notifiés par e-mail.' })
        }
      })
    },
  }
}

const API_TYPE = { paid: 'CONGE_PAYE', unpaid: 'CONGE_SANS_SOLDE', sick: 'MALADIE', birth: 'CONGE_NAISSANCE', death: 'CONGE_DECES' }

async function loadStats(key, teamId, ym) {
  statsState.key = key
  statsState.data = null
  statsState.error = ''
  let data = null
  let error = ''
  try {
    const response = await fetch(`/api/statistiques?mois=${encodeURIComponent(ym)}${teamId === 'all' ? '' : `&teamId=${teamId}`}`)
    if (!response.ok) throw new Error(`HTTP ${response.status}`)
    data = await response.json()
  } catch (err) {
    console.error('Statistics API error:', err)
    error = 'Impossible de charger les statistiques depuis la base de données.'
  }
  if (statsState.key !== key) return // un autre filtre a été choisi entre-temps
  statsState.data = data
  statsState.error = error
  if (data) statsState.equipes = data.equipes
  window.dispatchEvent(new Event('app:render'))
}

export function statsPage() {
  const { db, me } = store
  const isHr = me.role === 'hr'
  const teamId = isHr ? statsState.teamId || 'all' : String(resolveTeamId(teamOf(db, me.teamId)))
  const key = `${teamId}|${statsState.ym}`
  if (statsState.key !== key) loadStats(key, teamId, statsState.ym)
  const visibleTypes = Object.keys(TYPE_LABEL).filter((type) => statsState.type === 'all' || statsState.type === type)
  const colors = { paid: '#12806f', unpaid: '#64748b', sick: '#e11d48', birth: '#0ea5e9', death: '#f59e0b' }
  const controls = `${isHr ? select(option('all', 'Toutes les équipes', teamId === 'all') + statsState.equipes.map((team) => option(team.id, team.nom, teamId === String(team.id))).join(''), 'name="statsTeam"') : ''}${select(option('all', 'Tous les types', statsState.type === 'all') + Object.entries(TYPE_LABEL).map(([value, label]) => option(value, label, statsState.type === value)).join(''), 'name="statsType"')}${input(`name="statsMonth" type="month" value="${statsState.ym}" class="w-44"`)}`
  return {
    html: `${pageHeader('Statistiques', 'Absentéisme, acceptation des demandes et soldes, calculés depuis la base de données.', controls)}${statsState.error ? alertBox(esc(statsState.error)) : statsState.data ? statsBody(statsState.data, visibleTypes, colors) : card('<p class="text-sm text-muted">Chargement des statistiques…</p>')}`,
    mount(root) {
      root.querySelector('[name=statsTeam]')?.addEventListener('change', (event) => { statsState.teamId = event.target.value; window.dispatchEvent(new Event('app:render')) })
      root.querySelector('[name=statsType]').addEventListener('change', (event) => { statsState.type = event.target.value; window.dispatchEvent(new Event('app:render')) })
      root.querySelector('[name=statsMonth]').addEventListener('change', (event) => { if (!event.target.value) return; statsState.ym = event.target.value; window.dispatchEvent(new Event('app:render')) })
    },
  }
}

function statsBody(data, visibleTypes, colors) {
  const { totalJoursAbsence: total, joursOuvresDuMois: days, tauxAbsenteisme: rate, joursParType } = data.statistiques
  const sum = (types, field) => types.reduce((acc, type) => acc + (data.decisionsParType[API_TYPE[type]]?.[field] || 0), 0)
  const allTypes = Object.keys(TYPE_LABEL)
  const approved = sum(allTypes, 'approuvees')
  const decided = approved + sum(allTypes, 'refusees')
  const evolution = data.evolution.map((point) => ({ label: monthLabel(point.mois).slice(0, 3), value: Number(point.taux.toFixed(1)) }))
  const balanceRows = data.soldes.map((row) => `<tr>${td(`<span class="flex items-center gap-2 font-medium">${avatar(row.nom, 24)}${esc(row.nom)}</span>`)}${td(esc(row.equipe))}${td(`${row.anciennete} an(s)`)}${td(balanceGauge(row.solde), 'min-w-40')}</tr>`).join('')
  return `<div class="grid gap-4 sm:grid-cols-3">${stat("Jours d'absence", total, `${monthLabel(data.mois)} · ${days} jours ouvrés`)}${stat("Taux d'absentéisme", `${rate.toFixed(rate % 1 ? 1 : 0)} %`, `${total} j sur ${data.effectif} × ${days} j`)}${stat("Taux d'acceptation", decided ? `${Math.round(approved / decided * 100)} %` : '—', `${decided} demande(s) décidée(s)`)}</div><div class="mt-6 grid gap-6 xl:grid-cols-3">${card(`<h2 class="mb-4 font-bold">Répartition par type</h2>${donutChart(visibleTypes.map((type) => ({ label: TYPE_LABEL[type], value: joursParType[API_TYPE[type]] || 0, color: colors[type] })))}`)}${card(`<h2 class="mb-4 font-bold">Jours par équipe</h2>${barChart(data.joursParEquipe.map((row) => ({ label: row.equipe, value: row.jours })))}`)}${card(`<h2 class="mb-4 font-bold">Demandes acceptées / refusées</h2>${compareChart(sum(visibleTypes, 'approuvees'), sum(visibleTypes, 'refusees'))}`)}</div>${card(`<h2 class="mb-4 font-bold">Évolution du taux d'absentéisme</h2>${lineChart(evolution)}`, 'mt-6')}${card(`<h2 class="px-5 pt-5 font-bold">Soldes de congé payé restants</h2>${table(['Employé', 'Équipe', 'Ancienneté', 'Solde'], balanceRows)}`, 'mt-6', false)}`
}
