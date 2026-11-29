import {
  TYPE_LABEL, canDecideRequest, coverageIssues, fmt, fmtRange, hrUsers, managerOf, newId, seed, teamOf,
  userOf, validateEntry, workingDays,
} from './core.js'

const fakeHash = (password) => `$2b$12$${btoa(unescape(encodeURIComponent(password)) + '#salt').padEnd(53, 'k').slice(0, 53)}`
const ROLE_FROM_SERVER = { EMPLOYE: 'employee', MANAGER: 'manager', RH: 'hr' }
const norm = (text) => text.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase()

class AppStore {
  constructor() {
    this.db = seed()
    this.meId = null
    this.listeners = new Set()
  }
  get me() { return this.db.users.find((user) => user.id === this.meId) || null }
  subscribe(listener) { this.listeners.add(listener); return () => this.listeners.delete(listener) }
  notify() { this.listeners.forEach((listener) => listener()) }
  commit(update) { this.db = update(this.db); this.notify() }
  actor() { return this.meId || 'system' }
  log(db, action, detail, targetUserId) {
    return { ...db, logs: [{ id: newId(), at: Date.now(), actorId: this.actor(), action, detail, targetUserId }, ...db.logs] }
  }
  mail(db, toId, subject, body) {
    return toId ? { ...db, mails: [{ id: newId(), at: Date.now(), toId, subject, body }, ...db.mails] } : db
  }
  recipientsForReq(db, user) {
    return user.role === 'manager' ? hrUsers(db).map((hr) => hr.id) : [managerOf(db, user.teamId)?.id].filter(Boolean)
  }
  async initSession() {
    const response = await fetch('/api/me', { redirect: 'manual', headers: { Accept: 'application/json' } })
    if (response.type === 'opaqueredirect' || response.status === 401 || response.status === 403) {
      location.href = '/login.html'
      return
    }
    if (!response.ok) throw new Error(`/api/me a répondu ${response.status}`)
    const info = await response.json()
    const role = ROLE_FROM_SERVER[info.role] || 'employee'
	const local = norm(info.email.split('@')[0])
	const prenom = local.split('.')[0]
	let user = this.db.users.find((item) => item.email.toLowerCase() === info.email.toLowerCase())
	  || this.db.users.find((item) => norm(item.email.split('@')[0]) === local)
	  || this.db.users.find((item) => norm(item.name.split(' ')[0]) === prenom)
    if (!user) {
      user = { id: newId(), name: info.email.split('@')[0], email: info.email, role, teamId: null, balance: 0, seniority: 0 }
      this.db = { ...this.db, users: [...this.db.users, user] }
    } else if (user.role !== role) {
      this.db = { ...this.db, users: this.db.users.map((item) => item.id === user.id ? { ...item, role } : item) }
    }
    this.meId = user.id
    this.notify()
  }
  login(email, password) {
    const user = this.db.users.find((item) => item.email.toLowerCase() === email.trim().toLowerCase())
    if (!user || (user.hash !== fakeHash(password) && password !== 'demo')) return 'Identifiants incorrects.'
    this.loginAs(user.id)
    return null
  }
  loginAs(id) { sessionStorage.setItem('me', id); this.meId = id; location.hash = '/'; this.notify() }
  logout() { this.meId = null; location.href = '/logout' }
  reset() { this.db = seed(); this.initSession() }

  submit(params) {
    const db = this.db
    const user = userOf(db, params.userId)
    const days = workingDays(params.start, params.end, db.holidays)
    const errors = validateEntry(db, params)
    const base = { id: newId(), userId: params.userId, type: params.type, start: params.start, end: params.end, days: days.length, createdAt: Date.now(), proofRef: params.proof ? params.proofRef.trim() : undefined }
    const label = `${TYPE_LABEL[params.type]} ${fmtRange(params.start, params.end)} (${days.length} j)`
    if (errors.length && days.length) {
      const request = { ...base, status: 'rejected', reason: errors.join(' '), conflicts: errors }
      this.commit((current) => {
        let next = { ...current, reqs: [...current.reqs, request], conflictCount: current.conflictCount + errors.length }
        next = this.log(next, 'Refus à la saisie', `${user.name} : ${label} — ${errors[0]}`, user.id)
        return this.mail(next, user.id, 'Demande refusée', `${label}\n${errors.join('\n')}`)
      })
      return { ok: false, errors, req: request }
    }
    if (errors.length) return { ok: false, errors }
    const direct = Boolean(params.historical)
    const request = { ...base, status: direct ? 'approved' : 'pending', historical: direct || undefined, decidedBy: direct ? this.actor() : undefined }
    this.commit((current) => {
      let next = { ...current, reqs: [...current.reqs, request] }
      next = this.log(next, 'Création', `${user.name} : ${label}${direct ? ' (saisie historique)' : ''}`, user.id)
      if (direct) return this.mail(next, user.id, 'Absence enregistrée', label)
      for (const recipient of this.recipientsForReq(next, user)) next = this.mail(next, recipient, `Nouvelle demande de ${user.name}`, `${label}\nMerci de la traiter depuis « Demandes à valider ».`)
      return this.mail(next, user.id, 'Demande bien reçue', `${label}\nElle est en attente de validation.`)
    })
    return { ok: true, errors: [], req: request }
  }
  checkApprove(id) {
    const request = this.db.reqs.find((item) => item.id === id)
    const user = userOf(this.db, request.userId)
    return user.teamId ? coverageIssues(this.db, user.teamId, user.id, workingDays(request.start, request.end, this.db.holidays), request.id) : []
  }
  approve(id) {
    let changed = false
    this.commit((db) => {
      const request = db.reqs.find((item) => item.id === id)
      const user = request && userOf(db, request.userId)
      const actor = userOf(db, this.actor())
      if (!request || !user || !actor || !canDecideRequest(db, actor, request)) return db
      const issues = user.teamId ? coverageIssues(db, user.teamId, user.id, workingDays(request.start, request.end, db.holidays), request.id) : []
      let next = {
        ...db,
        conflictCount: db.conflictCount + (issues.length ? 1 : 0),
        reqs: db.reqs.map((item) => item.id === id ? { ...item, status: 'approved', decidedBy: this.actor(), conflicts: issues.length ? [`Effectif minimal confirmé par le valideur (${issues.length} jour(s))`] : item.conflicts } : item),
        users: db.users.map((item) => item.id === user.id && request.type === 'paid' ? { ...item, balance: item.balance - request.days } : item),
      }
      next = this.log(next, 'Approbation', `${user.name} : ${TYPE_LABEL[request.type]} ${fmtRange(request.start, request.end)}${issues.length ? ' (effectif minimal confirmé)' : ''}`, user.id)
      changed = true
      return this.mail(next, user.id, 'Votre demande est approuvée', `${TYPE_LABEL[request.type]} ${fmtRange(request.start, request.end)} — ${request.days} jour(s) ouvré(s).`)
    })
    return changed
  }
  reject(id, reason) {
    let changed = false
    this.commit((db) => {
      const request = db.reqs.find((item) => item.id === id)
      const user = request && userOf(db, request.userId)
      const actor = userOf(db, this.actor())
      if (!request || !user || !actor || !canDecideRequest(db, actor, request)) return db
      let next = { ...db, reqs: db.reqs.map((item) => item.id === id ? { ...item, status: 'rejected', reason: reason || 'Refusée par le valideur', decidedBy: this.actor() } : item) }
      next = this.log(next, 'Refus', `${user.name} : ${TYPE_LABEL[request.type]} ${fmtRange(request.start, request.end)}${reason ? ` — ${reason}` : ''}`, user.id)
      changed = true
      return this.mail(next, user.id, 'Votre demande est refusée', `${TYPE_LABEL[request.type]} ${fmtRange(request.start, request.end)}\nMotif : ${reason || 'non précisé'}`)
    })
    return changed
  }
  cancel(id) {
    this.commit((db) => {
      const request = db.reqs.find((item) => item.id === id)
      const user = userOf(db, request.userId)
      const refund = request.status === 'approved' && request.type === 'paid' && !request.historical
      let next = { ...db, reqs: db.reqs.map((item) => item.id === id ? { ...item, status: 'cancelled' } : item), users: db.users.map((item) => item.id === user.id && refund ? { ...item, balance: item.balance + request.days } : item) }
      next = this.log(next, 'Annulation', `${user.name} : ${TYPE_LABEL[request.type]} ${fmtRange(request.start, request.end)}`, user.id)
      for (const recipient of this.recipientsForReq(next, user)) next = this.mail(next, recipient, `Demande annulée par ${user.name}`, `${TYPE_LABEL[request.type]} ${fmtRange(request.start, request.end)}${refund ? '\nLe solde a été recrédité.' : ''}`)
      return next
    })
  }
  removeReq(id) {
    this.commit((db) => {
      const request = db.reqs.find((item) => item.id === id)
      const refund = request.status === 'approved' && request.type === 'paid' && !request.historical
      const next = { ...db, reqs: db.reqs.filter((item) => item.id !== id), users: db.users.map((item) => item.id === request.userId && refund ? { ...item, balance: item.balance + request.days } : item) }
      return this.log(next, 'Suppression', `${userOf(db, request.userId)?.name} : ${TYPE_LABEL[request.type]} ${fmtRange(request.start, request.end)}`, request.userId)
    })
  }
  updateReq(id, patch) {
    this.commit((db) => {
      const old = db.reqs.find((item) => item.id === id)
      const days = workingDays(patch.start, patch.end, db.holidays).length
      return this.log({ ...db, reqs: db.reqs.map((item) => item.id === id ? { ...item, ...patch, days } : item) }, 'Modification', `${userOf(db, old.userId)?.name} : demande mise à jour (${TYPE_LABEL[patch.type]} ${fmtRange(patch.start, patch.end)})`, old.userId)
    })
  }
  applyPlan(plan) {
    this.commit((db) => {
      let next = db
      for (const item of plan.items) {
        const request = next.reqs.find((entry) => entry.id === item.req.id)
        const user = request && userOf(next, request.userId)
        const actor = userOf(next, this.actor())
        if (!request || !user || !actor || !canDecideRequest(next, actor, request)) continue
        if (item.granted) {
          next = { ...next, reqs: next.reqs.map((entry) => entry.id === request.id ? { ...entry, status: 'approved', decidedBy: this.actor() } : entry), users: next.users.map((entry) => entry.id === user.id ? { ...entry, balance: entry.balance - request.days } : entry) }
          next = this.mail(next, user.id, 'Votre demande est approuvée', `Planification optimisée : ${fmtRange(request.start, request.end)} accordée.`)
        } else {
          const reason = `Planification optimisée : ${item.why || 'non retenue'}`
          next = { ...next, conflictCount: next.conflictCount + 1, reqs: next.reqs.map((entry) => entry.id === request.id ? { ...entry, status: 'rejected', reason, decidedBy: this.actor(), conflicts: [item.why || 'Effectif minimal non respecté'] } : entry) }
          next = this.mail(next, user.id, 'Votre demande est refusée', `${fmtRange(request.start, request.end)}\n${reason}`)
        }
      }
      return this.log(next, 'Optimisation', `Semaine ${fmt(plan.from, false)} – ${fmt(plan.to)} : ${plan.items.filter((item) => item.granted).length} accordée(s) sur ${plan.items.length}, valeur ${plan.value}`)
    })
  }
  upsertUser(user) {
    this.commit((db) => {
      const { password, ...values } = user
      if (values.id) return this.log({ ...db, users: db.users.map((item) => item.id === values.id ? { ...item, ...values, ...(password ? { hash: fakeHash(password) } : {}) } : item) }, 'Modification', `Compte ${values.name || userOf(db, values.id)?.name}`, values.id)
      const created = { id: newId(), name: values.name, email: values.email, role: values.role || 'employee', teamId: values.teamId || null, balance: values.balance || 0, seniority: values.seniority || 0, hash: fakeHash(password || 'changeme') }
      return this.log({ ...db, users: [...db.users, created] }, 'Création', `Compte ${created.name}`, created.id)
    })
  }
  removeUser(id) { this.commit((db) => this.log({ ...db, users: db.users.filter((user) => user.id !== id), reqs: db.reqs.filter((request) => request.userId !== id) }, 'Suppression', `Compte ${userOf(db, id)?.name}`)) }
  upsertTeam(team) { this.commit((db) => team.id ? this.log({ ...db, teams: db.teams.map((item) => item.id === team.id ? { ...item, ...team } : item) }, 'Modification', `Équipe ${team.name}`) : this.log({ ...db, teams: [...db.teams, { id: newId(), name: team.name, minStaff: team.minStaff || 1 }] }, 'Création', `Équipe ${team.name}`)) }
  removeTeam(id) { this.commit((db) => this.log({ ...db, teams: db.teams.filter((team) => team.id !== id), users: db.users.map((user) => user.teamId === id ? { ...user, teamId: null } : user) }, 'Suppression', `Équipe ${teamOf(db, id)?.name}`)) }
  upsertHoliday(holiday) { this.commit((db) => holiday.id ? this.log({ ...db, holidays: db.holidays.map((item) => item.id === holiday.id ? { ...item, ...holiday } : item) }, 'Modification', `Jour férié ${holiday.label}`) : this.log({ ...db, holidays: [...db.holidays, { id: newId(), date: holiday.date, label: holiday.label, kind: holiday.kind || 'fixed' }] }, 'Création', `Jour férié ${holiday.label} (${fmt(holiday.date)})`)) }
  removeHoliday(id) { this.commit((db) => this.log({ ...db, holidays: db.holidays.filter((holiday) => holiday.id !== id) }, 'Suppression', `Jour férié ${db.holidays.find((holiday) => holiday.id === id)?.label}`)) }
}

export const store = new AppStore()
