// Cloche des notifications (M1, sprint 6) : demande à Java toutes les 10 secondes s'il y a du
// nouveau (GET /api/notifications) et met l'écran à jour sans recharger la page.
// - manager / RH : une demande attend leur décision ; employé : sa demande est traitée.
// Les notifications déjà lues sont mémorisées dans le navigateur.
import { fmtRange, fmtTime } from './core.js'
import { TYPE_LIBELLE, invalider } from './serveur.js'
import { badge, cx, esc, showModal, toast } from './ui.js'

const INTERVALLE = 10_000
const CLE_LUES = 'notifications-lues'
const ICONE = '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9"/><path d="M10.3 21a1.9 1.9 0 0 0 3.4 0"/></svg>'

// Style propre à la cloche, chargé avec elle.
const style = document.createElement('link')
style.rel = 'stylesheet'
style.href = '/css/cloche.css'
document.head.append(style)

let liste = []
let connues = null // clés reçues au dernier appel ; null avant la première réponse
let aRelire = false // une demande est arrivée pendant que « À valider » n'était pas affichée
let lues = new Set(JSON.parse(localStorage.getItem(CLE_LUES) || '[]'))

// La date fait partie de la clé : après une remise à zéro de la base, les numéros repartent de 1.
const cle = (n) => `${n.nature}-${n.demandeId}-${n.date}`
const nonLues = () => liste.filter((n) => !lues.has(cle(n))).length
const libelleBouton = (nombre) => `Notifications${nombre ? ` (${nombre} non lue${nombre > 1 ? 's' : ''})` : ''}`

const titre = (n) => n.nature === 'A_VALIDER'
  ? `Nouvelle demande de ${n.employeNom}`
  : n.statut === 'APPROUVEE' ? 'Votre demande est approuvée' : 'Votre demande est refusée'
const texte = (n) => `${TYPE_LIBELLE[n.type] || n.type} · ${fmtRange(n.dateDebut, n.dateFin)}`

/** Bouton à placer dans l'en-tête ; le compteur est ensuite mis à jour sans redessiner la page. */
export function boutonCloche() {
  const nombre = nonLues()
  return `<button type="button" data-cloche class="cloche" aria-label="${libelleBouton(nombre)}" title="Notifications">${ICONE}<span data-cloche-nombre class="cloche-nombre" ${nombre ? '' : 'hidden'}>${nombre}</span></button>`
}

function afficherNombre() {
  const nombre = nonLues()
  document.querySelectorAll('[data-cloche]').forEach((bouton) => {
    bouton.setAttribute('aria-label', libelleBouton(nombre))
    const compteur = bouton.querySelector('[data-cloche-nombre]')
    compteur.textContent = nombre
    compteur.hidden = !nombre
  })
}

function marquerLues() {
  liste.forEach((n) => lues.add(cle(n)))
  lues = new Set([...lues].slice(-500))
  localStorage.setItem(CLE_LUES, JSON.stringify([...lues]))
  afficherNombre()
}

function ouvrir() {
  const lignes = liste.map((n) => `<li><button type="button" data-route="${n.nature === 'A_VALIDER' ? '/approvals' : '/mine'}" class="${cx('cloche-ligne', !lues.has(cle(n)) && 'cloche-ligne-nouvelle')}">
    <span class="flex items-center justify-between gap-2"><span class="text-sm font-semibold">${esc(titre(n))}</span>${lues.has(cle(n)) ? '' : badge('Nouveau', 'brand')}</span>
    <span class="block text-sm">${esc(texte(n))}</span>
    ${n.statut === 'REFUSEE' && n.motif ? `<span class="block text-sm text-rose-700">Motif : ${esc(n.motif)}</span>` : ''}
    <span class="block text-xs text-muted">${esc(fmtTime(n.date))}</span></button></li>`).join('')
  showModal({
    title: 'Notifications',
    body: lignes ? `<ul class="divide-y divide-line">${lignes}</ul>` : '<p class="py-8 text-center text-sm text-muted">Aucune notification.</p>',
    onOpen(root, close) {
      // La navigation elle-même est faite par app.js (data-route).
      root.querySelectorAll('[data-route]').forEach((ligne) => ligne.addEventListener('click', close))
    },
  })
  marquerLues()
}

async function actualiser() {
  let reponse
  try {
    reponse = await fetch('/api/notifications', { headers: { Accept: 'application/json' } })
    if (reponse.status === 401) { clearInterval(minuteur); return } // session expirée
    if (!reponse.ok) return
    liste = await reponse.json()
  } catch {
    return // serveur arrêté : nouvel essai dans 10 secondes
  }
  const nouvelles = connues ? liste.filter((n) => !connues.has(cle(n))) : []
  connues = new Set(liste.map(cle))
  afficherNombre()
  if (!nouvelles.length) return

  nouvelles.slice(0, 3).forEach((n) => toast({ tone: n.statut === 'REFUSEE' ? 'err' : n.statut === 'APPROUVEE' ? 'ok' : 'info', title: titre(n), text: texte(n) }))
  aRelire = true
  relireAValider()
}

/** Relit « À valider ». Les autres pages ne sont pas redessinées : un formulaire peut être en cours de saisie. */
function relireAValider() {
  if (!aRelire || (location.hash.slice(1) || document.body.dataset.route) !== '/approvals') return
  aRelire = false
  invalider('/api/validations')
}

document.addEventListener('click', (event) => { if (event.target.closest('[data-cloche]')) ouvrir() })
window.addEventListener('hashchange', relireAValider)
const minuteur = setInterval(actualiser, INTERVALLE)
actualiser()
