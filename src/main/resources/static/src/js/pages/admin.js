import { ROLE_LABEL, dow, fmt, fmtTime, members, teamOf, userOf } from '../core.js'
import { store } from '../store.js'
import { alertBox, avatar, badge, button, card, esc, field, input, option, pageHeader, select, showModal, table, td, toast } from '../ui.js'

const adminState = { holidayYear: '2027', logUser: '', logAction: '' }

export function employeesPage() {
  const { db } = store
  const rows = db.users.map((user) => `<tr class="hover:bg-slate-50/70">${td(`<span class="flex items-center gap-2 font-medium">${avatar(user.name, 26)}${esc(user.name)}</span>`)}${td(esc(user.email), 'text-muted')}${td(badge(ROLE_LABEL[user.role], user.role === 'hr' ? 'blue' : user.role === 'manager' ? 'brand' : 'slate'))}${td(esc(teamOf(db, user.teamId)?.name || '—'))}${td(user.role === 'hr' ? '—' : `${user.balance} j`)}${td(`${user.seniority} an(s)`)}${td(`<div class="flex justify-end gap-1">${button('', { variant: 'ghost', size: 'sm', attrs: `data-edit-user="${user.id}" aria-label="Modifier ${esc(user.name)}"`, iconName: 'edit' })}${button('', { variant: 'ghost', size: 'sm', attrs: `data-delete-user="${user.id}" aria-label="Supprimer ${esc(user.name)}"`, iconName: 'trash' })}</div>`)}</tr>`).join('')
  return {
    html: `${pageHeader('Employés', 'Comptes, rôles, équipes, soldes de congé payé et ancienneté.', button('Ajouter un employé', { attrs: 'data-add-user', iconName: 'plus' }))}${card(table(['Nom', 'E-mail', 'Rôle', 'Équipe', 'Solde', 'Ancienneté', ''], rows), '', false)}<p class="mt-3 flex items-center gap-2 text-xs text-muted">Les mots de passe sont stockés hachés et ne sont jamais affichés.</p>`,
    mount(root) {
      root.querySelector('[data-add-user]').addEventListener('click', () => openUserForm({ role: 'employee', balance: 0, seniority: 0, teamId: db.teams[0]?.id || null }))
      root.querySelectorAll('[data-edit-user]').forEach((node) => node.addEventListener('click', () => openUserForm({ ...db.users.find((user) => user.id === node.dataset.editUser) })))
      root.querySelectorAll('[data-delete-user]').forEach((node) => node.addEventListener('click', () => {
        const user = db.users.find((item) => item.id === node.dataset.deleteUser)
        showModal({ title: 'Supprimer le compte', body: `<p class="text-sm">Supprimer <b>${esc(user.name)}</b> ainsi que toutes ses demandes ?</p>`, footer: `${button('Annuler', { variant: 'secondary', attrs: 'data-cancel' })}${button('Supprimer', { variant: 'danger', attrs: 'data-confirm' })}`, onOpen(modal, close) { modal.querySelector('[data-cancel]').addEventListener('click', close); modal.querySelector('[data-confirm]').addEventListener('click', () => { store.removeUser(user.id); toast({ tone: 'ok', title: 'Compte supprimé' }); close() }) } })
      }))
    },
  }
}

function openUserForm(user) {
  const { db } = store
  const isEdit = Boolean(user.id)
  const roleOptions = Object.entries(ROLE_LABEL).map(([value, label]) => option(value, label, user.role === value)).join('')
  const teamOptions = option('', 'Aucune', !user.teamId) + db.teams.map((team) => option(team.id, team.name, user.teamId === team.id)).join('')
  showModal({
    title: isEdit ? 'Modifier le compte' : 'Nouveau compte',
    body: `<form id="user-form" class="space-y-4">${field('Nom', input(`name="name" required value="${esc(user.name || '')}"`))}${field('E-mail', input(`name="email" type="email" required value="${esc(user.email || '')}"`))}<div class="grid grid-cols-2 gap-4">${field('Rôle', select(roleOptions, 'name="role"'))}${field('Équipe', select(teamOptions, `name="teamId" ${user.role === 'hr' ? 'disabled' : ''}`))}${field('Solde de congé payé (j)', input(`name="balance" type="number" min="0" value="${user.balance || 0}"`))}${field('Ancienneté (années)', input(`name="seniority" type="number" min="0" value="${user.seniority || 0}"`))}</div>${field(isEdit ? 'Nouveau mot de passe' : 'Mot de passe', input(`name="password" type="password" ${isEdit ? '' : 'required'}`), isEdit ? "Laisser vide pour conserver l'actuel." : '')}</form>`,
    footer: `${button('Annuler', { variant: 'secondary', attrs: 'data-cancel' })}${button('Enregistrer', { attrs: 'form="user-form" type="submit"' })}`,
    onOpen(root, close) {
      const form = root.querySelector('#user-form')
      form.elements.role.addEventListener('change', () => { form.elements.teamId.disabled = form.elements.role.value === 'hr'; if (form.elements.role.value === 'hr') form.elements.teamId.value = '' })
      root.querySelector('[data-cancel]').addEventListener('click', close)
      form.addEventListener('submit', (event) => {
        event.preventDefault(); const data = new FormData(form)
        store.upsertUser({ id: user.id, name: data.get('name'), email: data.get('email'), role: data.get('role'), teamId: data.get('role') === 'hr' ? null : data.get('teamId') || null, balance: Number(data.get('balance')), seniority: Number(data.get('seniority')), password: data.get('password') || undefined })
        toast({ tone: 'ok', title: isEdit ? 'Compte modifié' : 'Compte créé' }); close()
      })
    },
  })
}

export function teamsPage() {
  const { db } = store
  const cards = db.teams.map((team) => card(`<div class="flex items-start justify-between"><div><h2 class="text-lg font-bold">${esc(team.name)}</h2><p class="text-sm text-muted">Manager : ${esc(db.users.find((user) => user.teamId === team.id && user.role === 'manager')?.name || 'non défini')}</p></div><div class="flex gap-1">${button('', { variant: 'ghost', size: 'sm', attrs: `data-assign-team="${team.id}" aria-label="Affecter les membres"`, iconName: 'users' })}${button('', { variant: 'ghost', size: 'sm', attrs: `data-edit-team="${team.id}" aria-label="Modifier"`, iconName: 'edit' })}${button('', { variant: 'ghost', size: 'sm', attrs: `data-delete-team="${team.id}" aria-label="Supprimer"`, iconName: 'trash' })}</div></div><div class="mt-4 grid grid-cols-2 gap-3"><div class="rounded-lg bg-slate-50 p-3"><p class="text-xs text-muted">Membres</p><p class="font-display text-2xl font-bold">${members(db, team.id).length}</p></div><div class="rounded-lg bg-brand-50 p-3"><p class="text-xs text-brand-800">Effectif minimal</p><p class="font-display text-2xl font-bold text-brand-800">${team.minStaff}</p></div></div><div class="mt-4 flex -space-x-2">${members(db, team.id).map((user) => `<span title="${esc(user.name)}" class="rounded-full ring-2 ring-white">${avatar(user.name, 30)}</span>`).join('')}</div>`)).join('')
  return {
    html: `${pageHeader('Équipes', "Définissez l'effectif minimal à garantir chaque jour ouvré.", button('Ajouter une équipe', { attrs: 'data-add-team', iconName: 'plus' }))}<div class="grid gap-4 md:grid-cols-2">${cards}</div>`,
    mount(root) {
      root.querySelector('[data-add-team]').addEventListener('click', () => openTeamForm({ minStaff: 1 }))
      root.querySelectorAll('[data-edit-team]').forEach((node) => node.addEventListener('click', () => openTeamForm(db.teams.find((team) => team.id === node.dataset.editTeam))))
      root.querySelectorAll('[data-delete-team]').forEach((node) => node.addEventListener('click', () => { if (confirm("Supprimer cette équipe ?")) { store.removeTeam(node.dataset.deleteTeam); toast({ tone: 'ok', title: 'Équipe supprimée' }) } }))
      root.querySelectorAll('[data-assign-team]').forEach((node) => node.addEventListener('click', () => openTeamAssignment(db.teams.find((team) => team.id === node.dataset.assignTeam))))
    },
  }
}

function openTeamForm(team) {
  showModal({
    title: team.id ? "Modifier l'équipe" : 'Nouvelle équipe',
    body: `<form id="team-form" class="space-y-4">${field("Nom de l'équipe", input(`name="name" required value="${esc(team.name || '')}"`))}${field('Effectif minimal', input(`name="minStaff" type="number" min="1" required value="${team.minStaff || 1}"`), 'Nombre minimum de présents chaque jour ouvré.')}</form>`,
    footer: `${button('Annuler', { variant: 'secondary', attrs: 'data-cancel' })}${button('Enregistrer', { attrs: 'form="team-form" type="submit"' })}`,
    onOpen(root, close) { root.querySelector('[data-cancel]').addEventListener('click', close); root.querySelector('#team-form').addEventListener('submit', (event) => { event.preventDefault(); const data = new FormData(event.currentTarget); store.upsertTeam({ id: team.id, name: data.get('name'), minStaff: Number(data.get('minStaff')) }); toast({ tone: 'ok', title: 'Équipe enregistrée' }); close() }) },
  })
}

function openTeamAssignment(team) {
  const { db } = store
  const users = db.users.filter((user) => user.role !== 'hr')
  showModal({
    title: `Membres de l'équipe ${team.name}`,
    body: `<p class="mb-4 text-sm text-muted">Sélectionnez les employés rattachés à cette équipe.</p><form id="assignment-form" class="divide-y divide-line rounded-lg border border-line">${users.map((user) => `<label class="flex cursor-pointer items-center gap-3 px-3 py-3 hover:bg-slate-50"><input name="members" value="${user.id}" type="checkbox" class="size-4 accent-brand-700" ${user.teamId === team.id ? 'checked' : ''}>${avatar(user.name, 27)}<span class="flex-1 text-sm font-medium">${esc(user.name)}</span>${badge(ROLE_LABEL[user.role], user.role === 'manager' ? 'brand' : 'slate')}</label>`).join('')}</form><div id="assignment-warning"></div>`,
    footer: `${button('Annuler', { variant: 'secondary', attrs: 'data-cancel' })}${button('Enregistrer les affectations', { attrs: 'data-save-assignment' })}`,
    onOpen(root, close) {
      root.querySelector('[data-cancel]').addEventListener('click', close)
      root.querySelector('[data-save-assignment]').addEventListener('click', () => {
        const selected = new Set(new FormData(root.querySelector('#assignment-form')).getAll('members'))
        users.forEach((user) => { if (selected.has(user.id) && user.teamId !== team.id) store.upsertUser({ id: user.id, teamId: team.id }); if (!selected.has(user.id) && user.teamId === team.id) store.upsertUser({ id: user.id, teamId: null }) })
        toast({ tone: 'ok', title: 'Affectations mises à jour' }); close()
      })
    },
  })
}

export function holidaysPage() {
  const { db } = store
  const list = db.holidays.filter((holiday) => holiday.date.startsWith(adminState.holidayYear)).sort((a, b) => a.date.localeCompare(b.date))
  const rows = list.map((holiday) => `<tr>${td(esc(fmt(holiday.date)), 'whitespace-nowrap font-medium')}${td(esc(holiday.label))}${td(badge(holiday.kind === 'religious' ? 'Fête religieuse · saisie annuelle' : 'Date fixe', holiday.kind === 'religious' ? 'amber' : 'slate'))}${td(dow(holiday.date) >= 5 ? badge('Week-end (sans effet)') : badge('Jour ouvré neutralisé', 'blue'))}${td(`<div class="flex justify-end gap-1">${button('', { variant: 'ghost', size: 'sm', attrs: `data-edit-holiday="${holiday.id}"`, iconName: 'edit' })}${button('', { variant: 'ghost', size: 'sm', attrs: `data-delete-holiday="${holiday.id}"`, iconName: 'trash' })}</div>`)}</tr>`).join('')
  return {
    html: `${pageHeader('Jours fériés', 'Jours fériés tunisiens. Les fêtes religieuses dépendent du calendrier lunaire : à saisir chaque année.', `${select(['2026', '2027', '2028'].map((year) => option(year, year, adminState.holidayYear === year)).join(''), 'name="holidayYear"')}${button('Ajouter', { attrs: 'data-add-holiday', iconName: 'plus' })}`)}${card(table(['Date', 'Intitulé', 'Catégorie', 'Effet', ''], rows, `Aucun jour férié saisi pour ${adminState.holidayYear}.`), '', false)}`,
    mount(root) {
      root.querySelector('[name=holidayYear]').addEventListener('change', (event) => { adminState.holidayYear = event.target.value; window.dispatchEvent(new Event('app:render')) })
      root.querySelector('[data-add-holiday]').addEventListener('click', () => openHolidayForm({ date: `${adminState.holidayYear}-01-01`, label: '', kind: 'fixed' }))
      root.querySelectorAll('[data-edit-holiday]').forEach((node) => node.addEventListener('click', () => openHolidayForm(db.holidays.find((item) => item.id === node.dataset.editHoliday))))
      root.querySelectorAll('[data-delete-holiday]').forEach((node) => node.addEventListener('click', () => { store.removeHoliday(node.dataset.deleteHoliday); toast({ tone: 'ok', title: 'Jour férié supprimé' }) }))
    },
  }
}

function openHolidayForm(holiday) {
  showModal({
    title: holiday.id ? 'Modifier le jour férié' : 'Nouveau jour férié',
    body: `<form id="holiday-form" class="space-y-4">${field('Date', input(`name="date" type="date" required value="${holiday.date}"`))}${field('Intitulé', input(`name="label" required value="${esc(holiday.label)}" placeholder="Ex. : Aïd el-Fitr"`))}${field('Catégorie', select(`${option('fixed', 'Jour férié à date fixe', holiday.kind === 'fixed')}${option('religious', 'Fête religieuse — date annuelle', holiday.kind === 'religious')}`, 'name="kind"'))}</form>`,
    footer: `${button('Annuler', { variant: 'secondary', attrs: 'data-cancel' })}${button('Enregistrer', { attrs: 'form="holiday-form" type="submit"' })}`,
    onOpen(root, close) { root.querySelector('[data-cancel]').addEventListener('click', close); root.querySelector('#holiday-form').addEventListener('submit', (event) => { event.preventDefault(); const data = new FormData(event.currentTarget); store.upsertHoliday({ id: holiday.id, date: data.get('date'), label: data.get('label'), kind: data.get('kind') }); toast({ tone: 'ok', title: 'Jour férié enregistré' }); close() }) },
  })
}

export function logsPage() {
  const { db } = store
  const list = db.logs.filter((log) => (!adminState.logUser || log.actorId === adminState.logUser || log.targetUserId === adminState.logUser) && (!adminState.logAction || log.action === adminState.logAction))
  const rows = list.map((log) => `<tr>${td(esc(fmtTime(log.at)), 'whitespace-nowrap text-muted')}${td(esc(userOf(db, log.actorId)?.name || 'Système'), 'font-medium')}${td(badge(esc(log.action), /Refus|Suppression|Annulation/.test(log.action) ? 'red' : /Approbation|Optimisation/.test(log.action) ? 'green' : 'slate'))}${td(esc(log.detail))}</tr>`).join('')
  const actions = [...new Set(db.logs.map((log) => log.action))]
  return {
    html: `${pageHeader('Journal des actions', 'Qui a fait quoi, et quand : création, approbation, refus, annulation, optimisation.', `${select(option('', 'Tous les employés') + db.users.map((user) => option(user.id, user.name, adminState.logUser === user.id)).join(''), 'name="logUser"')}${select(option('', 'Toutes les actions') + actions.map((action) => option(action, action, adminState.logAction === action)).join(''), 'name="logAction"')}`)}${card(table(['Date', 'Auteur', 'Action', 'Détail'], rows, 'Aucune action enregistrée.'), '', false)}`,
    mount(root) { root.querySelector('[name=logUser]').addEventListener('change', (event) => { adminState.logUser = event.target.value; window.dispatchEvent(new Event('app:render')) }); root.querySelector('[name=logAction]').addEventListener('change', (event) => { adminState.logAction = event.target.value; window.dispatchEvent(new Event('app:render')) }) },
  }
}

export function mailsPage() {
  const { db, me } = store
  const list = db.mails.filter((mail) => mail.toId === me.id)
  return { html: `${pageHeader('Notifications par e-mail', 'Aperçu des mails automatiques reçus : demande reçue, décision prise, annulation.')}<div class="space-y-3">${list.length ? list.map((mail) => card(`<div class="flex items-start justify-between gap-3"><div><p class="font-semibold">${esc(mail.subject)}</p><p class="text-xs text-muted">À : ${esc(me.email)} · de : noreply@entreprise.tn</p></div><span class="whitespace-nowrap text-xs text-muted">${esc(fmtTime(mail.at))}</span></div><p class="mt-3 whitespace-pre-line text-sm text-muted">${esc(mail.body)}</p>`)).join('') : card('<p class="py-8 text-center text-sm text-muted">Aucun e-mail reçu pour le moment.</p>')}</div>` }
}
