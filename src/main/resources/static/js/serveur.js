// Accès aux API REST pour les pages de la maquette branchées sur le serveur (M2 :
// équipes, employés, jours fériés, validations, journal des actions).
// Les données lues sont gardées en mémoire ; la page est redessinée à leur arrivée.
import { alertBox, button, esc, showModal, toast } from './ui.js'

/** Appel REST : renvoie le JSON, ou lève une erreur avec le message du serveur. */
export async function api(method, url, body) {
  let res
  try {
    res = await fetch(url, {
      method,
      headers: body ? { 'Content-Type': 'application/json', Accept: 'application/json' } : { Accept: 'application/json' },
      body: body ? JSON.stringify(body) : undefined,
    })
  } catch {
    throw new Error("Serveur injoignable : vérifiez que l'application est démarrée.")
  }
  if (res.status === 204) return null
  const data = await res.json().catch(() => null)
  if (!res.ok) {
    if (data?.message) throw new Error(data.message)
    if (res.status === 401) throw new Error('Votre session a expiré : reconnectez-vous.')
    if (res.status === 403) throw new Error("Vous n'avez pas accès à cette action.")
    throw new Error(`Erreur inattendue du serveur (code ${res.status}).`)
  }
  return data
}

export const redessiner = () => window.dispatchEvent(new Event('app:render'))

const cache = new Map()

/** Lit une URL une seule fois : { data, erreur, chargement }. La page est redessinée à la réponse. */
export function lire(url) {
  let entree = cache.get(url)
  if (!entree) {
    entree = { data: null, erreur: '', chargement: true }
    cache.set(url, entree)
    api('GET', url)
      .then((data) => { entree.data = data })
      .catch((e) => { entree.erreur = e.message })
      .finally(() => { entree.chargement = false; redessiner() })
  }
  return entree
}

/** Oublie les données des URL qui commencent par l'un des préfixes (elles seront relues). */
export function invalider(...prefixes) {
  for (const url of [...cache.keys()]) if (prefixes.some((p) => url.startsWith(p))) cache.delete(url)
  redessiner()
}

/** Bloc affiché tant que les données ne sont pas arrivées, ou en cas d'erreur ; null quand tout est prêt. */
export function etatChargement(...entrees) {
  const erreur = entrees.find((e) => e.erreur)?.erreur
  if (erreur) return alertBox(esc(erreur), 'red', 'Impossible de charger les données')
  if (entrees.some((e) => e.chargement)) return '<p class="py-8 text-center text-sm text-muted">Chargement…</p>'
  return null
}

/** Fenêtre de formulaire : l'erreur du serveur s'affiche dans la fenêtre, qui reste ouverte. */
export function ouvrirFormulaire({ titre, corps, envoyer, succes, apres, bouton = 'Enregistrer', danger = false }) {
  showModal({
    title: titre,
    body: `<form id="api-form" class="space-y-4"><div data-form-error></div>${corps}</form>`,
    footer: `${button('Annuler', { variant: 'secondary', attrs: 'type="button" data-cancel' })}${button(bouton, { variant: danger ? 'danger' : 'primary', attrs: 'form="api-form" type="submit" data-save' })}`,
    onOpen(root, close) {
      const form = root.querySelector('#api-form')
      const save = root.querySelector('[data-save]')
      root.querySelector('[data-cancel]').addEventListener('click', close)
      form.addEventListener('submit', async (event) => {
        event.preventDefault()
        save.disabled = true
        try {
          await envoyer(new FormData(form))
          close()
          toast({ tone: 'ok', title: succes })
          apres?.()
        } catch (e) {
          root.querySelector('[data-form-error]').innerHTML = alertBox(esc(e.message), 'red', 'Action impossible')
          save.disabled = false
        }
      })
    },
  })
}

/** Confirmation (suppression, approbation) : l'erreur du serveur s'affiche dans la fenêtre. */
export function confirmer({ titre, message, bouton, envoyer, succes, apres }) {
  showModal({
    title: titre,
    body: `<div data-form-error class="mb-3"></div><div class="text-sm">${message}</div>`,
    footer: `${button('Annuler', { variant: 'secondary', attrs: 'data-cancel' })}${bouton}`,
    onOpen(root, close) {
      const ok = root.querySelector('[data-confirm]')
      root.querySelector('[data-cancel]').addEventListener('click', close)
      ok.addEventListener('click', async () => {
        ok.disabled = true
        try {
          await envoyer()
          close()
          toast({ tone: 'ok', title: succes })
          apres?.()
        } catch (e) {
          root.querySelector('[data-form-error]').innerHTML = alertBox(esc(e.message), 'red', 'Action impossible')
          ok.disabled = false
        }
      })
    },
  })
}

export const jours = (n) => `${Number(n).toLocaleString('fr-FR', { maximumFractionDigits: 2 })} j`

export const TYPE_LIBELLE = {
  CONGE_PAYE: 'Congé payé',
  CONGE_SANS_SOLDE: 'Congé sans solde',
  MALADIE: 'Maladie',
  CONGE_NAISSANCE: 'Congé de naissance',
  CONGE_DECES: 'Congé de décès',
}
