import { store } from './store.js'
import { avatar, cx, esc, icon, toast } from './ui.js'
import { openRequestDetail } from './common.js'
import { boutonCloche } from './cloche.js'
import { dashboardPage, forbiddenPage } from './pages/dashboard.js'
import { approvalsPage, calendarPage, myRequestsPage, newRequestPage } from './pages/requests.js'
import { optimizationPage, statsPage } from './pages/planning.js'
import { employeesPage, holidaysPage, logsPage, mailsPage, teamsPage } from './pages/admin.js'
import { profilePage } from './pages/profile.js'
import { ROLE_LABEL } from './core.js'

const routes = [
  ['/', 'Tableau de bord', 'dashboard', ['employee', 'manager', 'hr'], dashboardPage],
  ['/new', 'Nouvelle demande', 'plus', ['employee', 'manager'], newRequestPage],
  ['/mine', 'Mes demandes', 'list', ['employee', 'manager'], myRequestsPage],
  ['/approvals', 'À valider', 'clipboard', ['manager'], approvalsPage],
  ['/approvals', 'Demandes', 'clipboard', ['hr'], approvalsPage],
  ['/new', 'Saisir une absence', 'plus', ['hr'], newRequestPage],
  ['/my-calendar', 'Mon calendrier', 'calendar', ['employee', 'manager'], () => calendarPage(true)],
  ['/calendar', "Calendrier d'équipe", 'calendar', ['employee', 'manager', 'hr'], () => calendarPage(false)],
  ['/optimize', 'Optimisation', 'wand', ['manager'], optimizationPage],
  ['/stats', 'Statistiques', 'chart', ['manager', 'hr'], statsPage],
  ['/employees', 'Employés', 'users', ['hr'], employeesPage, 'Administration'],
  ['/teams', 'Équipes', 'team', ['hr'], teamsPage, 'Administration'],
  ['/holidays', 'Jours fériés', 'holiday', ['hr'], holidaysPage, 'Administration'],
  ['/logs', 'Journal des actions', 'clock', ['hr'], logsPage, 'Administration'],
  ['/mails', 'E-mails reçus', 'mail', ['employee', 'manager', 'hr'], mailsPage],
  ['/profile', 'Mon profil', 'user', ['employee', 'manager', 'hr'], profilePage],
].map(([path, label, iconName, roles, page, group]) => ({ path, label, icon: iconName, roles, page, group }))

const appRoot = document.querySelector('#app')
let mobileOpen = false
let rendering = false
const currentPath = () => location.hash.slice(1) || document.body.dataset.route || '/'

function navigation(items, path, me) {
  const mailCount = store.db.mails.filter((mail) => mail.toId === me.id).length
  const links = items.map((item, index) => `${item.group && items[index - 1]?.group !== item.group ? `<p class="mb-1 mt-5 px-3 text-[11px] font-semibold uppercase tracking-wider text-brand-400">${esc(item.group)}</p>` : ''}<button data-route="${item.path}" aria-current="${path === item.path ? 'page' : 'false'}" class="${cx('flex w-full cursor-pointer items-center gap-3 rounded-lg px-3 py-2.5 text-sm font-medium transition', path === item.path ? 'bg-white text-brand-900' : 'hover:bg-white/10')}">${icon(item.icon)}${esc(item.label)}${item.path === '/mails' && mailCount ? `<span class="ml-auto rounded-full bg-brand-500 px-2 text-[11px] text-white">${mailCount}</span>` : ''}</button>`).join('')
  return `<nav class="flex h-full flex-col bg-brand-900 text-brand-100"><div class="flex items-center gap-3 px-5 py-5 font-display text-lg font-bold text-white"><span class="flex size-9 items-center justify-center rounded-lg bg-white/10">${icon('calendar', 19)}</span>Présence<span class="ml-auto">${boutonCloche()}</span></div><div class="flex-1 space-y-0.5 overflow-y-auto px-3">${links}</div><div class="border-t border-white/10 p-3"><div class="flex items-center gap-3 rounded-lg px-2 py-2">${avatar(me.name, 34)}<div class="min-w-0 flex-1"><p class="truncate text-sm font-semibold text-white">${esc(me.name)}</p><p class="text-xs text-brand-200">${esc(ROLE_LABEL[me.role])}</p></div></div><button data-logout class="mt-1 flex w-full cursor-pointer items-center gap-3 rounded-lg px-3 py-2 text-sm hover:bg-white/10">${icon('logout', 17)}Se déconnecter</button><button data-reset class="flex w-full cursor-pointer items-center gap-3 rounded-lg px-3 py-2 text-xs text-brand-200 hover:bg-white/10">${icon('reset', 15)}Actualiser les données</button></div></nav>`
}

function render() {
  if (rendering) return
  rendering = true
  try {
    const me = store.me
    if (!me) {
      appRoot.innerHTML = '<p class="p-8 text-sm text-muted">Chargement…</p>'
      return
    }
    const path = currentPath()
    const navItems = routes.filter((item) => item.roles.includes(me.role))
    const match = routes.find((item) => item.path === path && item.roles.includes(me.role))
    const page = match ? match.page() : routes.some((item) => item.path === path) || path !== '/' ? forbiddenPage() : dashboardPage()
    const side = navigation(navItems, path, me)
    appRoot.innerHTML = `<div class="min-h-screen lg:pl-64"><aside class="fixed inset-y-0 left-0 hidden w-64 lg:block">${side}</aside>${mobileOpen ? `<div class="fixed inset-0 z-40 bg-ink/50" data-mobile-backdrop><aside class="h-full w-72">${side}</aside></div>` : ''}<header class="sticky top-0 z-30 flex items-center justify-between border-b border-line bg-white/90 px-4 py-3 backdrop-blur lg:hidden"><button data-mobile-menu aria-label="Menu" class="cursor-pointer rounded-md p-1.5 hover:bg-slate-100">${icon(mobileOpen ? 'close' : 'menu', 20)}</button><span class="font-display font-bold">Présence</span><span class="flex items-center gap-3">${boutonCloche()}${avatar(me.name)}</span></header><main class="mx-auto max-w-6xl p-4 sm:p-8" id="page-content">${page.html}</main></div>`
    page.mount?.(appRoot.querySelector('#page-content'))
    appRoot.querySelectorAll('[data-logout]').forEach((node) => node.addEventListener('click', () => store.logout()))
    appRoot.querySelectorAll('[data-reset]').forEach((node) => node.addEventListener('click', () => store.actualiser().then(() => toast({ tone: 'info', title: 'Données relues depuis la base' })).catch((e) => toast({ tone: 'err', title: 'Lecture impossible', text: e.message }))))
    appRoot.querySelector('[data-mobile-menu]')?.addEventListener('click', () => { mobileOpen = !mobileOpen; render() })
    appRoot.querySelector('[data-mobile-backdrop]')?.addEventListener('click', (event) => { if (event.target === event.currentTarget) { mobileOpen = false; render() } })
  } finally {
    rendering = false
  }
}

document.addEventListener('click', (event) => {
  const route = event.target.closest('button[data-route], a[data-route], [data-route]:not(body)')
  if (route) {
    event.preventDefault()
    mobileOpen = false
    if (currentPath() === route.dataset.route) render()
    else location.hash = route.dataset.route
    return
  }
  const detail = event.target.closest('[data-request-detail]')
  if (detail) {
    event.preventDefault()
    event.stopPropagation()
    openRequestDetail(detail.dataset.requestDetail)
  }
})

addEventListener('hashchange', render)
addEventListener('hashchange', () => { if (store.me) store.actualiser().catch((error) => console.error(error)) })
addEventListener('app:render', render)
store.subscribe(render)
render()
store.initSession().catch((error) => {
  console.error(error)
  appRoot.innerHTML = '<p class="p-8 text-sm">Impossible de joindre le serveur.</p>'
})
