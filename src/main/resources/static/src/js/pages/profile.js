import { ROLE_LABEL, teamOf } from '../core.js'
import { store } from '../store.js'
import { avatar, badge, card, esc, icon, pageHeader } from '../ui.js'

export function profilePage() {
  const { db, me } = store
  const info = (label, value) => `<div><dt class="text-xs font-medium uppercase tracking-wide text-muted">${esc(label)}</dt><dd class="mt-1 font-medium">${esc(value)}</dd></div>`
  return {
    html: `${pageHeader('Mon profil', 'Informations personnelles et professionnelles associées à votre compte.')}<div class="grid gap-6 lg:grid-cols-[280px_1fr]">${card(`<div class="text-center"><span class="mx-auto inline-flex rounded-full ring-4 ring-brand-50">${avatar(me.name, 84)}</span><h2 class="mt-4 text-xl font-bold">${esc(me.name)}</h2>${badge(ROLE_LABEL[me.role], me.role === 'hr' ? 'blue' : me.role === 'manager' ? 'brand' : 'slate')}<p class="mt-3 text-sm text-muted">${esc(me.email)}</p></div>`)}<div class="space-y-6">${card(`<h2 class="flex items-center gap-2 font-bold">${icon('user')}Informations professionnelles</h2><dl class="mt-5 grid gap-5 sm:grid-cols-2">${info('Équipe', teamOf(db, me.teamId)?.name || 'Ressources humaines')}${info('Rôle et permissions', ROLE_LABEL[me.role])}${info('Ancienneté', `${me.seniority} an(s)`)}${info('Solde de congé payé', me.role === 'hr' ? 'Non applicable' : `${me.balance} jour(s) ouvré(s)`)}</dl>`)}${card(`<h2 class="flex items-center gap-2 font-bold">${icon('lock')}Sécurité et confidentialité</h2><ul class="mt-4 space-y-3 text-sm text-muted"><li>Mot de passe stocké sous forme hachée, jamais affiché.</li><li>Accès aux écrans contrôlé selon votre rôle.</li><li>Les références de justificatifs sont limitées au manager concerné et aux RH.</li></ul>`)}</div></div>`,
  }
}
