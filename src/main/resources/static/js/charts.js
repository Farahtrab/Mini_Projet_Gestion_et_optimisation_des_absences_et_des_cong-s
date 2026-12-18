import { esc } from './ui.js'

const palette = ['#12806f', '#0ea5e9', '#f59e0b', '#e11d48', '#64748b']
const empty = (text) => `<div class="flex min-h-40 items-center justify-center rounded-lg border border-dashed border-line bg-slate-50/60 px-6 text-center text-sm text-muted">${esc(text)}</div>`

export function barChart(data, unit = 'j', emptyText = 'Aucune donnée sur la période.') {
  const max = Math.max(0, ...data.map((d) => d.value))
  if (!max) return empty(emptyText)
  return `<div class="space-y-3" role="img" aria-label="${esc(data.map((d) => `${d.label} : ${d.value} ${unit}`).join(', '))}">${data.map((d, i) => `<div class="grid grid-cols-[110px_1fr_42px] items-center gap-3 text-sm"><span class="truncate text-muted" title="${esc(d.label)}">${esc(d.label)}</span><div class="h-3 overflow-hidden rounded-full bg-slate-100"><div class="h-full rounded-full" style="width:${Math.max(3, d.value / max * 100)}%;background:${d.color || palette[i % palette.length]}"></div></div><span class="text-right font-semibold">${d.value} ${unit}</span></div>`).join('')}</div>`
}
export function donutChart(data, centerLabel = 'jours') {
  const total = data.reduce((sum, d) => sum + d.value, 0)
  if (!total) return empty('Aucune absence sur la période.')
  let cursor = 0
  const stops = data.map((d, i) => { const start = cursor; cursor += d.value / total * 100; return `${d.color || palette[i % palette.length]} ${start}% ${cursor}%` }).join(',')
  return `<div class="flex flex-col items-center gap-5 sm:flex-row"><div class="relative size-40 shrink-0 rounded-full" style="background:conic-gradient(${stops})"><div class="absolute inset-7 flex flex-col items-center justify-center rounded-full bg-white"><span class="font-display text-3xl font-bold">${total}</span><span class="text-xs text-muted">${esc(centerLabel)}</span></div></div><ul class="w-full space-y-2 text-sm">${data.map((d, i) => `<li class="flex items-center gap-2"><i class="size-2.5 rounded-full" style="background:${d.color || palette[i % palette.length]}"></i><span class="flex-1 text-muted">${esc(d.label)}</span><b>${d.value}</b><span class="w-10 text-right text-xs text-muted">${Math.round(d.value / total * 100)}%</span></li>`).join('')}</ul></div>`
}
export function lineChart(data, unit = '%') {
  if (!data.some((d) => d.value)) return empty('Aucune variation mesurable sur cette période.')
  const max = Math.max(1, ...data.map((d) => d.value)); const w = 600; const h = 190; const px = 42; const py = 22
  const point = (d, i) => ({ x: px + i * (w - px * 2) / Math.max(1, data.length - 1), y: h - py - d.value / max * (h - py * 2) })
  const path = data.map((d, i) => `${i ? 'L' : 'M'} ${point(d, i).x} ${point(d, i).y}`).join(' ')
  return `<svg viewBox="0 0 ${w} ${h}" class="h-52 w-full overflow-visible" role="img">${[0, .25, .5, .75, 1].map((r) => `<line x1="${px}" x2="${w - px}" y1="${py + r * (h - py * 2)}" y2="${py + r * (h - py * 2)}" stroke="#e2e8ec"/>`).join('')}<path d="${path}" fill="none" stroke="#12806f" stroke-width="4" stroke-linecap="round"/>${data.map((d, i) => { const p = point(d, i); return `<g><circle cx="${p.x}" cy="${p.y}" r="5" fill="white" stroke="#12806f" stroke-width="3"><title>${esc(d.label)} : ${d.value}${unit}</title></circle><text x="${p.x}" y="${h - 2}" text-anchor="middle" font-size="11" fill="#5b6b75">${esc(d.label)}</text></g>` }).join('')}</svg><div class="flex items-center justify-center gap-2 text-xs text-muted"><i class="h-0.5 w-5 bg-brand-600"></i>Taux d'absentéisme</div>`
}
export const compareChart = (accepted, rejected) => barChart([{ label: 'Acceptées', value: accepted, color: '#10b981' }, { label: 'Refusées', value: rejected, color: '#e11d48' }], '', 'Aucune demande décidée.')
