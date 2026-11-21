import { STATUS_LABEL } from './core.js'

export const esc = (value = '') => String(value).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c])
export const cx = (...values) => values.filter(Boolean).join(' ')

const paths = {
  dashboard: '<rect width="7" height="9" x="3" y="3" rx="1"/><rect width="7" height="5" x="14" y="3" rx="1"/><rect width="7" height="9" x="14" y="12" rx="1"/><rect width="7" height="5" x="3" y="16" rx="1"/>',
  calendar: '<path d="M8 2v4M16 2v4M3 10h18"/><rect width="18" height="18" x="3" y="4" rx="2"/>',
  plus: '<path d="M12 5v14M5 12h14"/>',
  list: '<path d="M9 6h11M9 12h11M9 18h11"/><path d="M4 6h.01M4 12h.01M4 18h.01"/>',
  check: '<path d="m5 12 4 4L19 6"/>',
  clipboard: '<rect width="14" height="18" x="5" y="3" rx="2"/><path d="M9 3V1h6v2M9 12l2 2 4-4"/>',
  users: '<path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M22 21v-2a4 4 0 0 0-3-3.87M16 3.13a4 4 0 0 1 0 7.75"/>',
  chart: '<path d="M3 3v18h18"/><path d="m7 16 4-5 4 3 5-7"/>',
  wand: '<path d="m15 4 5 5L8 21l-5-5Z"/><path d="m14 4 1-2M20 10l2 1M19 4l2-2M4 10 2 1"/>',
  mail: '<rect width="20" height="16" x="2" y="4" rx="2"/><path d="m22 7-10 6L2 7"/>',
  user: '<circle cx="12" cy="8" r="4"/><path d="M4 22a8 8 0 0 1 16 0"/>',
  logout: '<path d="M10 17l5-5-5-5M15 12H3"/><path d="M14 3h7v18h-7"/>',
  reset: '<path d="M3 12a9 9 0 1 0 3-6.7L3 8"/><path d="M3 3v5h5"/>',
  trash: '<path d="M3 6h18M8 6V4h8v2M19 6l-1 15H6L5 6M10 11v6M14 11v6"/>',
  edit: '<path d="M12 20h9"/><path d="M16.5 3.5a2.1 2.1 0 0 1 3 3L8 18l-4 1 1-4Z"/>',
  close: '<path d="M18 6 6 18M6 6l12 12"/>',
  download: '<path d="M12 3v12m0 0 4-4m-4 4-4-4M4 19h16"/>',
  info: '<circle cx="12" cy="12" r="10"/><path d="M12 16v-4M12 8h.01"/>',
  alert: '<path d="M10.3 3.5 1.8 18a2 2 0 0 0 1.7 3h17a2 2 0 0 0 1.7-3L13.7 3.5a2 2 0 0 0-3.4 0Z"/><path d="M12 9v4M12 17h.01"/>',
  lock: '<rect width="18" height="12" x="3" y="10" rx="2"/><path d="M7 10V7a5 5 0 0 1 10 0v3"/>',
  team: '<circle cx="9" cy="8" r="3"/><circle cx="17" cy="8" r="3"/><path d="M3 21v-2a6 6 0 0 1 12 0v2M13 21v-2a6 6 0 0 1 8-5.7"/>',
  clock: '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>',
  holiday: '<path d="M4 11h16v10H4zM12 11v10M4 15h16"/><path d="M7 7c-2 0-3-1-3-2s1-2 2-2c2 0 6 4 6 8M17 7c2 0 3-1 3-2s-1-2-2-2c-2 0-6 4-6 8"/>',
  menu: '<path d="M4 6h16M4 12h16M4 18h16"/>',
  chevronLeft: '<path d="m15 18-6-6 6-6"/>',
  chevronRight: '<path d="m9 18 6-6-6-6"/>',
}

export function icon(name, size = 18, className = '') {
  return `<svg class="${esc(className)}" width="${size}" height="${size}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${paths[name] || paths.info}</svg>`
}

export const button = (text, { variant = 'primary', size = 'md', attrs = '', iconName = '', className = '' } = {}) => {
  const variants = { primary: 'bg-brand-700 text-white hover:bg-brand-800 shadow-sm', secondary: 'bg-white text-ink border border-line hover:bg-slate-50', danger: 'bg-white text-rose-700 border border-rose-200 hover:bg-rose-50', ghost: 'text-muted hover:bg-slate-100' }
  return `<button ${attrs} class="${cx('inline-flex items-center justify-center gap-2 rounded-lg font-medium transition disabled:opacity-50 disabled:pointer-events-none cursor-pointer', size === 'sm' ? 'h-8 px-3 text-[13px]' : 'h-10 px-4 text-sm', variants[variant], className)}">${iconName ? icon(iconName, size === 'sm' ? 14 : 16) : ''}${text}</button>`
}
export const card = (content, className = '', pad = true) => `<section class="${cx('rounded-xl border border-line bg-white', pad && 'p-5', className)}">${content}</section>`
export const pageHeader = (title, desc = '', actions = '') => `<header class="mb-6 flex flex-wrap items-end justify-between gap-3"><div><h1 class="text-2xl font-bold">${esc(title)}</h1>${desc ? `<p class="mt-1 max-w-2xl text-sm text-muted">${esc(desc)}</p>` : ''}</div><div class="flex flex-wrap gap-2">${actions}</div></header>`
const tones = { slate: 'bg-slate-100 text-slate-700', green: 'bg-emerald-50 text-emerald-800', amber: 'bg-amber-50 text-amber-800', red: 'bg-rose-50 text-rose-800', blue: 'bg-sky-50 text-sky-800', brand: 'bg-brand-50 text-brand-800' }
export const badge = (content, tone = 'slate') => `<span class="${cx('inline-flex items-center gap-1 whitespace-nowrap rounded-full px-2.5 py-0.5 text-xs font-medium', tones[tone])}">${content}</span>`
export const statusBadge = (status) => badge(`<span class="size-1.5 rounded-full bg-current"></span>${STATUS_LABEL[status]}`, { pending: 'amber', approved: 'green', rejected: 'red', cancelled: 'slate' }[status])
export const avatar = (name, size = 28) => `<span style="width:${size}px;height:${size}px;font-size:${size * .42}px" class="inline-flex shrink-0 items-center justify-center rounded-full bg-brand-100 font-semibold text-brand-800">${esc(name?.[0] || '?')}</span>`
export const field = (label, control, hint = '') => `<label class="block"><span class="mb-1.5 block text-[13px] font-medium">${esc(label)}</span>${control}${hint ? `<span class="mt-1 block text-xs text-muted">${esc(hint)}</span>` : ''}</label>`
export const input = (attrs = '') => `<input ${attrs} class="h-10 w-full rounded-lg border border-line bg-white px-3 text-sm placeholder:text-slate-400 hover:border-slate-300 focus-visible:border-brand-500 disabled:bg-slate-50">`
export const select = (options, attrs = '') => `<select ${attrs} class="h-10 w-full cursor-pointer rounded-lg border border-line bg-white px-3 text-sm hover:border-slate-300 focus-visible:border-brand-500 disabled:bg-slate-50">${options}</select>`
export const option = (value, label, selected = false) => `<option value="${esc(value)}" ${selected ? 'selected' : ''}>${esc(label)}</option>`
export const alertBox = (content, tone = 'red', title = '') => {
  const classes = { red: 'border-rose-200 bg-rose-50 text-rose-900', amber: 'border-amber-200 bg-amber-50 text-amber-900', blue: 'border-sky-200 bg-sky-50 text-sky-900', green: 'border-emerald-200 bg-emerald-50 text-emerald-900' }
  return `<div role="alert" class="rounded-lg border px-4 py-3 text-sm ${classes[tone]}">${title ? `<p class="font-semibold">${esc(title)}</p>` : ''}${content}</div>`
}
export const stat = (label, value, sub = '', danger = false) => card(`<p class="text-[13px] text-muted">${esc(label)}</p><p class="mt-1 font-display text-3xl font-bold ${danger ? 'text-rose-700' : ''}">${value}</p>${sub ? `<p class="mt-1 text-xs text-muted">${esc(sub)}</p>` : ''}`)
export const table = (heads, rows, empty = 'Aucun élément à afficher.') => `<div class="overflow-x-auto"><table class="w-full min-w-[640px] text-left text-sm"><thead><tr class="border-b border-line text-xs uppercase tracking-wide text-muted">${heads.map((h) => `<th class="whitespace-nowrap px-4 py-3 font-medium">${esc(h)}</th>`).join('')}</tr></thead><tbody class="divide-y divide-line">${rows}</tbody></table>${rows ? '' : `<p class="px-4 py-10 text-center text-sm text-muted">${esc(empty)}</p>`}</div>`
export const td = (content, className = '') => `<td class="px-4 py-3 align-middle ${className}">${content}</td>`
export const balanceGauge = (value, max = 20) => {
  const pct = Math.min(100, Math.max(0, value / max * 100))
  const color = pct < 25 ? 'bg-rose-500' : pct < 50 ? 'bg-amber-500' : 'bg-brand-600'
  return `<div class="flex items-center gap-3"><div class="h-2.5 flex-1 overflow-hidden rounded-full bg-slate-100"><div class="h-full rounded-full ${color}" style="width:${pct}%"></div></div><span class="w-10 text-right text-sm font-semibold">${value} j</span></div>`
}

export function showModal({ title, body, footer = '', wide = false, onOpen }) {
  const root = document.querySelector('#modal-root')
  root.innerHTML = `<div class="fixed inset-0 z-50 flex items-end justify-center bg-ink/40 p-0 sm:items-center sm:p-4" data-modal-backdrop><div role="dialog" aria-modal="true" aria-label="${esc(title)}" class="flex max-h-[92vh] w-full flex-col rounded-t-2xl bg-white shadow-xl sm:rounded-2xl ${wide ? 'sm:max-w-2xl' : 'sm:max-w-md'}"><div class="flex items-center justify-between border-b border-line px-5 py-4"><h2 class="text-base font-bold">${esc(title)}</h2><button aria-label="Fermer" data-modal-close class="cursor-pointer rounded-md p-1 text-muted hover:bg-slate-100">${icon('close')}</button></div><div class="overflow-y-auto px-5 py-4">${body}</div>${footer ? `<div class="flex flex-wrap justify-end gap-2 border-t border-line bg-slate-50/60 px-5 py-3 sm:rounded-b-2xl">${footer}</div>` : ''}</div></div>`
  const close = () => { root.innerHTML = ''; document.removeEventListener('keydown', escapeClose) }
  const escapeClose = (event) => { if (event.key === 'Escape') close() }
  root.querySelector('[data-modal-close]').addEventListener('click', close)
  root.querySelector('[data-modal-backdrop]').addEventListener('mousedown', (event) => { if (event.target === event.currentTarget) close() })
  document.addEventListener('keydown', escapeClose)
  onOpen?.(root, close)
  return close
}

export function toast({ title, text = '', tone = 'ok' }) {
  const root = document.querySelector('#toast-root')
  const node = document.createElement('div')
  node.className = 'flex gap-3 rounded-xl border border-line bg-white p-3.5 shadow-lg'
  node.innerHTML = `${icon(tone === 'err' ? 'alert' : tone === 'ok' ? 'check' : 'info', 20, tone === 'err' ? 'text-rose-600' : tone === 'ok' ? 'text-emerald-600' : 'text-sky-600')}<div><p class="text-sm font-semibold">${esc(title)}</p>${text ? `<p class="text-xs text-muted">${esc(text)}</p>` : ''}</div>`
  root.append(node)
  setTimeout(() => node.remove(), 4800)
}
