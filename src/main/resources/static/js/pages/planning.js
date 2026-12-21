import { TYPE_LABEL, addDays, dow, fmtRange, fmtTime, members, monthLabel, teamOf, userOf } from '../core.js'
import { store } from '../store.js'
import { alertBox, avatar, badge, balanceGauge, button, card, esc, field, input, option, pageHeader, select, stat, table, td, toast } from '../ui.js'
import { barChart, compareChart, donutChart, lineChart } from '../charts.js'
import { TYPE_LIBELLE, etatChargement, lire } from '../serveur.js'

const optimizationState = { from: '2027-08-16', to: '2027-08-20', plan: null, emptyMsg: '', running: false, applying: false, done: false }
const statsState = { ym: '2027-07', teamId: '', type: 'all' }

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
  else if (!optimizationState.plan) result = `${optimizationState.emptyMsg ? `<div class="mt-6">${alertBox(esc(optimizationState.emptyMsg), 'amber', 'Aucune demande en attente')}</div>` : ''}${card(`<h2 class="px-5 pt-5 font-bold">Demandes concurrentes sur la période</h2>${table(['Employé', 'Période', 'Jours', 'Déposée le'], pendingRows, 'Aucune demande en attente sur cette période.')}`, 'mt-6', false)}`
  else {
    const plan = optimizationState.plan
    const block = (title, subtitle, items, highlight) => card(`<div class="px-5 pt-5"><h2 class="font-bold">${esc(title)}</h2><p class="text-xs text-muted">${esc(subtitle)}</p></div>${table(['Employé', 'Score', 'Valeur', 'Décision'], items.map((item) => `<tr>${td(`<span class="font-medium">${esc(item.employeNom || userOf(db, item.req?.userId)?.name)}</span><span class="block text-xs text-muted">${item.days ?? item.req?.days} j · ${item.rotation ? 'rotation +5' : 'pas de rotation'}</span>`)}${td(item.score)}${td(item.value)}${td(item.granted ? badge('Accordée', 'green') : `${badge('Refusée', 'red')}<span class="mt-0.5 block text-xs text-muted">${esc(item.why)}</span>`)}</tr>`).join(''))}`, highlight ? 'ring-2 ring-brand-500/30' : '', false)
    result = `<div class="mt-6 space-y-6"><div class="grid gap-4 md:grid-cols-3">${stat('Valeur de la planification optimisée', plan.value, `${plan.items.filter((item) => item.granted).length} demande(s) accordée(s)`)}${stat("Traitement par ordre d'arrivée", plan.fifoValue, `${plan.fifo.filter((item) => item.granted).length} demande(s) accordée(s)`)}${stat('Gain', `${plan.value - plan.fifoValue >= 0 ? '+' : ''}${plan.value - plan.fifoValue}`, 'Valeur = Σ score × jours ouvrés accordés')}</div><div class="grid gap-6 xl:grid-cols-2">${block('Proposition optimisée', plan.method, plan.items, true)}${block("Comparaison : ordre d'arrivée", 'Première demande déposée, première servie', plan.fifo, false)}</div>${alertBox("La rotation vaut 1 si l'employé n'a eu aucun congé accordé le même mois l'an dernier. L'effectif minimal n'est jamais violé.", 'blue', 'Priorité = 5 × rotation + min(ancienneté, 10)')}<div class="flex justify-end gap-2">${button('Annuler', { variant: 'secondary', attrs: 'data-plan-cancel' })}${button(optimizationState.done ? 'Planification validée' : optimizationState.applying ? 'Validation…' : 'Valider la proposition', { attrs: `data-plan-apply ${optimizationState.done || optimizationState.applying ? 'disabled' : ''}` })}</div></div>`
  }
  const staffSummary = optimizationState.plan
    ? `${optimizationState.plan.items.length} demande(s) évaluée(s) · effectif minimal ${optimizationState.plan.minStaff ?? team.minStaff}/${optimizationState.plan.totalStaff ?? members(db, team.id).length}`
    : `${pending.length} demande(s) en attente · effectif minimal ${team.minStaff}/${members(db, team.id).length}`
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
          } else {
            optimizationState.plan = null
            optimizationState.emptyMsg = `Aucune demande de congé payé EN_ATTENTE trouvée en base de données pour cette équipe entre le ${optimizationState.from} et le ${optimizationState.to}.`
            toast({ tone: 'info', title: 'Aucune demande concurrente', text: 'Aucune demande de congé payé en attente sur cette période.' })
          }
        } catch (err) {
          console.error('Optimisation API error:', err)
          optimizationState.plan = null
          toast({ tone: 'err', title: 'Erreur serveur', text: "Impossible d'exécuter l'optimisation côté serveur." })
        } finally {
          optimizationState.running = false
          window.dispatchEvent(new Event('app:render'))
        }
      })
      root.querySelector('[data-plan-cancel]')?.addEventListener('click', () => { optimizationState.plan = null; optimizationState.done = false; window.dispatchEvent(new Event('app:render')) })
      root.querySelector('[data-plan-apply]')?.addEventListener('click', async () => {
        const plan = optimizationState.plan
        if (!plan || optimizationState.done || optimizationState.applying) return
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
          optimizationState.done = true
          await store.actualiser()
          toast({ tone: 'ok', title: 'Planification validée', text: validation.message || 'Décisions enregistrées en base.' })
        } catch (err) {
          console.error('Validation API error:', err)
          toast({ tone: 'err', title: 'Erreur de validation', text: "Impossible d'enregistrer les décisions en base de données." })
        } finally {
          optimizationState.applying = false
          window.dispatchEvent(new Event('app:render'))
        }
      })
    },
  }
}

// Statistiques (M2, sprint 5) : page de la maquette branchée sur l'API de M1
// GET /api/statistiques?mois=AAAA-MM&equipeId= (RH : toutes les équipes ou une seule ; manager : son équipe).
const COULEURS_TYPE = { CONGE_PAYE: '#12806f', CONGE_SANS_SOLDE: '#64748b', MALADIE: '#e11d48', CONGE_NAISSANCE: '#0ea5e9', CONGE_DECES: '#f59e0b' }

export function statsPage() {
  const { me } = store
  const isHr = me.role === 'hr'
  if (!statsState.teamId) statsState.teamId = 'all'
  const params = new URLSearchParams({ mois: statsState.ym })
  if (isHr && statsState.teamId !== 'all') params.set('equipeId', statsState.teamId)
  const stats = lire(`/api/statistiques?${params}`)
  const equipes = isHr ? lire('/api/equipes') : { data: [], erreur: '', chargement: false }
  const choixEquipe = isHr ? select(option('all', 'Toutes les équipes', statsState.teamId === 'all') + (equipes.data || []).map((team) => option(team.id, team.nom, String(team.id) === statsState.teamId)).join(''), 'name="statsTeam"') : ''
  const choixType = select(option('all', 'Tous les types', statsState.type === 'all') + Object.entries(TYPE_LIBELLE).map(([value, label]) => option(value, label, statsState.type === value)).join(''), 'name="statsType"')
  const controls = `${choixEquipe}${choixType}${input(`name="statsMonth" type="month" value="${statsState.ym}" class="w-44"`)}`
  const mount = (root) => {
    root.querySelector('[name=statsTeam]')?.addEventListener('change', (event) => { statsState.teamId = event.target.value; window.dispatchEvent(new Event('app:render')) })
    root.querySelector('[name=statsType]').addEventListener('change', (event) => { statsState.type = event.target.value; window.dispatchEvent(new Event('app:render')) })
    root.querySelector('[name=statsMonth]').addEventListener('change', (event) => { if (event.target.value) { statsState.ym = event.target.value; window.dispatchEvent(new Event('app:render')) } })
  }
  const entete = pageHeader('Statistiques', 'Absentéisme, acceptation des demandes, soldes et conflits.', controls)
  const attente = etatChargement(stats, equipes)
  if (attente) return { html: `${entete}${card(attente)}`, mount }

  const data = stats.data
  const total = data.total
  const types = Object.keys(TYPE_LIBELLE).filter((type) => statsState.type === 'all' || statsState.type === type)
  const decisions = statsState.type === 'all' ? { approuvees: total.demandesApprouvees, refusees: total.demandesRefusees } : (total.decisionsParType?.[statsState.type] || { approuvees: 0, refusees: 0 })
  const taux = (valeur) => `${Number(valeur).toLocaleString('fr-FR', { maximumFractionDigits: 1 })} %`
  const evolution = data.evolution.map((point) => ({ label: monthLabel(point.mois).slice(0, 3), value: point.tauxAbsenteisme }))
  const balanceRows = data.soldes.map((solde) => `<tr>${td(`<span class="flex items-center gap-2 font-medium">${avatar(solde.nom, 24)}${esc(solde.nom)}</span>`)}${td(esc(solde.equipeNom))}${td(`${solde.anciennete} an(s)`)}${td(balanceGauge(Number(solde.soldeConge)), 'min-w-40')}</tr>`).join('')
  return {
    html: `${entete}<div class="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">${stat("Jours d'absence", total.joursAbsence, `${monthLabel(data.mois)} · ${data.joursOuvresDuMois} jours ouvrés`)}${stat("Taux d'absentéisme", taux(total.tauxAbsenteisme), `${total.joursAbsence} j sur ${total.effectif} × ${data.joursOuvresDuMois} j`)}${stat("Taux d'acceptation", total.tauxAcceptation == null ? '—' : taux(total.tauxAcceptation), `${total.demandesApprouvees + total.demandesRefusees} demande(s) décidée(s)`)}${stat('Conflits détectés', total.conflitsDetectes, 'Cumul depuis le début', Boolean(total.conflitsDetectes))}</div><div class="mt-6 grid gap-6 xl:grid-cols-3">${card(`<h2 class="mb-4 font-bold">Répartition par type</h2>${donutChart(types.map((type) => ({ label: TYPE_LIBELLE[type], value: total.joursParType[type] || 0, color: COULEURS_TYPE[type] })))}`)}${card(`<h2 class="mb-4 font-bold">Jours par équipe</h2>${barChart(data.equipes.map((equipe) => ({ label: equipe.equipeNom, value: equipe.resume.joursAbsence })))}`)}${card(`<h2 class="mb-4 font-bold">Demandes acceptées / refusées</h2>${compareChart(decisions.approuvees, decisions.refusees)}`)}</div>${card(`<h2 class="mb-4 font-bold">Évolution du taux d'absentéisme</h2>${lineChart(evolution)}`, 'mt-6')}${card(`<h2 class="px-5 pt-5 font-bold">Soldes de congé payé restants</h2>${table(['Employé', 'Équipe', 'Ancienneté', 'Solde'], balanceRows, 'Aucun employé.')}`, 'mt-6', false)}`,
    mount,
  }
}
