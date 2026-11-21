export const TYPE_LABEL = {
    paid: 'Congé payé',
    unpaid: 'Congé sans solde',
    sick: 'Maladie',
    birth: 'Congé de naissance',
    death: 'Congé de décès',
};
export const STATUS_LABEL = {
    pending: 'En attente',
    approved: 'Approuvée',
    rejected: 'Refusée',
    cancelled: 'Annulée',
};
export const ROLE_LABEL = { employee: 'Employé', manager: 'Manager', hr: 'Ressources humaines' };
export const NEEDS_PROOF = ['sick', 'birth', 'death'];
export const SENSITIVE = ['sick', 'birth', 'death'];
export const MAX_PAID_CONSECUTIVE = 15;
export const NOTICE_DAYS = 7;
/* ---------- dates (ISO yyyy-mm-dd, UTC) ---------- */
export const d2s = (d) => d.toISOString().slice(0, 10);
export const s2d = (s) => new Date(s + 'T00:00:00Z');
export const addDays = (s, n) => {
    const d = s2d(s);
    d.setUTCDate(d.getUTCDate() + n);
    return d2s(d);
};
export const todayStr = () => {
    const n = new Date();
    return `${n.getFullYear()}-${String(n.getMonth() + 1).padStart(2, '0')}-${String(n.getDate()).padStart(2, '0')}`;
};
export const diffDays = (a, b) => Math.round((s2d(b).getTime() - s2d(a).getTime()) / 864e5);
export const dow = (s) => (s2d(s).getUTCDay() + 6) % 7; // 0 = lundi
export const fmt = (s, withYear = true) => s2d(s).toLocaleDateString('fr-FR', { day: 'numeric', month: 'short', ...(withYear ? { year: 'numeric' } : {}), timeZone: 'UTC' });
export const fmtLong = (s) => s2d(s).toLocaleDateString('fr-FR', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric', timeZone: 'UTC' });
export const fmtRange = (a, b) => (a === b ? fmt(a) : `${fmt(a, false)} – ${fmt(b)}`);
export const fmtTime = (t) => new Date(t).toLocaleString('fr-FR', { day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit' });
export const isWorking = (s, hol) => dow(s) < 5 && !hol.some((h) => h.date === s);
export const workingDays = (a, b, hol) => {
    const out = [];
    for (let c = a; c <= b; c = addDays(c, 1))
        if (isWorking(c, hol))
            out.push(c);
    return out;
};
export const monthDays = (ym) => {
    const [y, m] = ym.split('-').map(Number);
    const last = new Date(Date.UTC(y, m, 0)).getUTCDate();
    return { first: `${ym}-01`, last: `${ym}-${String(last).padStart(2, '0')}` };
};
export const monthLabel = (ym) => s2d(ym + '-01').toLocaleDateString('fr-FR', { month: 'long', year: 'numeric', timeZone: 'UTC' });
/* ---------- accessors ---------- */
export const userOf = (db, id) => db.users.find((u) => u.id === id);
export const teamOf = (db, id) => db.teams.find((t) => t.id === id);
export const members = (db, teamId) => db.users.filter((u) => u.teamId === teamId);
export const managerOf = (db, teamId) => db.users.find((u) => u.teamId === teamId && u.role === 'manager');
export const hrUsers = (db) => db.users.filter((u) => u.role === 'hr');
export const isActive = (r) => r.status === 'pending' || r.status === 'approved';
export const overlaps = (a, b) => a.start <= b.end && b.start <= a.end;
export const canDecideRequest = (db, actor, r) => {
    const owner = userOf(db, r.userId);
    if (!owner || r.status !== 'pending')
        return false;
    if (actor.role === 'hr')
        return owner.role === 'manager';
    return actor.role === 'manager' && owner.role === 'employee' && !!actor.teamId && owner.teamId === actor.teamId;
};
/** Jours où l'équipe passerait sous l'effectif minimal si `userId` s'absentait sur `days`. */
export function coverageIssues(db, teamId, userId, days, excludeReq) {
    const team = teamOf(db, teamId);
    if (!team)
        return [];
    const size = members(db, teamId).length;
    const out = [];
    for (const d of days) {
        const absent = new Set([userId]);
        for (const r of db.reqs) {
            if (r.status !== 'approved' || r.id === excludeReq)
                continue;
            const u = userOf(db, r.userId);
            if (u?.teamId === teamId && r.start <= d && d <= r.end)
                absent.add(r.userId);
        }
        const present = size - absent.size;
        if (present < team.minStaff)
            out.push({ date: d, present, min: team.minStaff });
    }
    return out;
}
/** Au moins une période de même durée (jours ouvrés), la plus proche, où la couverture est respectée. */
export function suggestAlternatives(db, r, max = 2) {
    const u = userOf(db, r.userId);
    if (!u?.teamId)
        return [];
    const n = r.days;
    const found = [];
    const own = db.reqs.filter((x) => x.userId === r.userId && isActive(x) && x.id !== r.id);
    for (let k = 1; k <= 90 && found.length < max * 2; k++) {
        for (const sh of [k, -k]) {
            const start = addDays(r.start, sh);
            if (!isWorking(start, db.holidays))
                continue;
            let end = start;
            let cnt = 1;
            while (cnt < n) {
                end = addDays(end, 1);
                if (isWorking(end, db.holidays))
                    cnt++;
            }
            const days = workingDays(start, end, db.holidays);
            if (own.some((x) => overlaps(x, { start, end })))
                continue;
            if (coverageIssues(db, u.teamId, u.id, days, r.id).length)
                continue;
            if (diffDays(todayStr(), start) < NOTICE_DAYS && r.type === 'paid')
                continue;
            found.push({ start, end, shift: sh });
        }
    }
    return found.sort((a, b) => Math.abs(a.shift) - Math.abs(b.shift)).slice(0, max);
}
/* ---------- validation à la saisie ---------- */
export function validateEntry(db, p) {
    const out = [];
    const u = userOf(db, p.userId);
    const days = workingDays(p.start, p.end, db.holidays);
    if (p.end < p.start)
        return ['Dates incohérentes : la fin précède le début.'];
    if (!days.length)
        return ['Aucun jour ouvré sur cette période.'];
    if (p.type === 'paid') {
        if (!p.historical && diffDays(todayStr(), p.start) < NOTICE_DAYS)
            out.push(`Délai de prévenance non respecté : un congé payé doit être demandé ${NOTICE_DAYS} jours à l'avance.`);
        if (days.length > MAX_PAID_CONSECUTIVE)
            out.push(`Durée maximale dépassée : ${days.length} jours ouvrés demandés, ${MAX_PAID_CONSECUTIVE} autorisés.`);
        if (!p.historical && u.balance < days.length)
            out.push(`Solde insuffisant : ${u.balance} jour(s) disponible(s), ${days.length} demandé(s).`);
    }
    if (NEEDS_PROOF.includes(p.type) && (!p.proof || !p.proofRef.trim()))
        out.push('Justificatif manquant : cochez « justificatif fourni » et saisissez sa référence.');
    const other = db.reqs.find((x) => x.userId === p.userId && isActive(x) && overlaps(x, p));
    if (other)
        out.push(`Chevauchement avec une autre absence (${TYPE_LABEL[other.type].toLowerCase()} du ${fmt(other.start, false)} au ${fmt(other.end)}).`);
    return out;
}
export function scoreOf(db, r) {
    const u = userOf(db, r.userId);
    const y = Number(r.start.slice(0, 4)) - 1;
    const m = r.start.slice(5, 7);
    const rotation = db.reqs.some((x) => x.userId === u.id && x.status === 'approved' && x.type !== 'sick' && x.start.slice(0, 4) === String(y) && (x.start.slice(5, 7) === m || x.end.slice(5, 7) === m))
        ? 0
        : 1;
    return { rotation, score: 5 * rotation + Math.min(u.seniority, 10) };
}
function simulate(db, teamId, order) {
    // null = accordée, sinon motif de refus
    const work = { ...db, reqs: db.reqs.map((r) => ({ ...r })) };
    const res = new Map();
    const bal = new Map(db.users.map((u) => [u.id, u.balance]));
    for (const r of order) {
        const wr = work.reqs.find((x) => x.id === r.id);
        const days = workingDays(r.start, r.end, db.holidays);
        if ((bal.get(r.userId) ?? 0) < days.length) {
            res.set(r.id, 'Solde insuffisant');
            continue;
        }
        const iss = coverageIssues(work, teamId, r.userId, days, r.id);
        if (iss.length) {
            res.set(r.id, `Effectif minimal non respecté (${fmt(iss[0].date, false)})`);
            continue;
        }
        wr.status = 'approved';
        bal.set(r.userId, (bal.get(r.userId) ?? 0) - days.length);
        res.set(r.id, null);
    }
    return res;
}
export function optimize(db, teamId, from, to) {
    const cand = db.reqs.filter((r) => r.status === 'pending' && r.type === 'paid' && userOf(db, r.userId)?.role === 'employee' && userOf(db, r.userId)?.teamId === teamId && overlaps(r, { start: from, end: to }));
    const base = db.reqs.filter((r) => !cand.includes(r));
    const clean = { ...db, reqs: base };
    const scored = cand.map((r) => ({ r, ...scoreOf(db, r) }));
    const val = (ids) => scored.filter((s) => ids.has(s.r.id)).reduce((a, s) => a + s.score * s.r.days, 0);
    // 1. glouton par priorité décroissante
    const order = [...scored].sort((a, b) => b.score - a.score || a.r.createdAt - b.r.createdAt).map((s) => s.r);
    let res = simulate({ ...clean, reqs: [...base, ...cand] }, teamId, order);
    let granted = new Set([...res].filter(([, v]) => v === null).map(([k]) => k));
    // 2. recherche locale : échange 1 accordée contre 1 refusée si la valeur augmente
    let improved = true;
    while (improved) {
        improved = false;
        for (const g of [...granted]) {
            for (const rf of order.filter((o) => !granted.has(o.id))) {
                const trial = [rf, ...order.filter((o) => o.id !== rf.id && o.id !== g), order.find((o) => o.id === g)];
                const r2 = simulate({ ...clean, reqs: [...base, ...cand] }, teamId, trial);
                const g2 = new Set([...r2].filter(([, v]) => v === null).map(([k]) => k));
                if (val(g2) > val(granted)) {
                    granted = g2;
                    res = r2;
                    improved = true;
                    break;
                }
            }
            if (improved)
                break;
        }
    }
    const mk = (rs, ord) => ord.map((r) => {
        const s = scored.find((x) => x.r.id === r.id);
        const ok = rs.get(r.id) === null;
        return { req: r, score: s.score, rotation: s.rotation, value: ok ? s.score * r.days : 0, granted: ok, why: rs.get(r.id) ?? undefined };
    });
    const items = mk(res, order);
    const fifoOrder = [...cand].sort((a, b) => a.createdAt - b.createdAt);
    const fifo = mk(simulate({ ...clean, reqs: [...base, ...cand] }, teamId, fifoOrder), fifoOrder);
    return {
        teamId,
        from,
        to,
        items,
        value: items.reduce((a, i) => a + i.value, 0),
        fifo,
        fifoValue: fifo.reduce((a, i) => a + i.value, 0),
        method: 'Glouton par priorité + recherche locale (échanges)',
    };
}
/* ---------- statistiques ---------- */
export function stats(db, teamIds, ym) {
    const { first, last } = monthDays(ym);
    const wd = workingDays(first, last, db.holidays);
    const mem = db.users.filter((u) => u.teamId && teamIds.includes(u.teamId));
    const byType = { paid: 0, unpaid: 0, sick: 0, birth: 0, death: 0 };
    const perTeam = {};
    let total = 0;
    for (const r of db.reqs) {
        if (r.status !== 'approved')
            continue;
        const u = userOf(db, r.userId);
        if (!u?.teamId || !teamIds.includes(u.teamId))
            continue;
        const n = workingDays(r.start < first ? first : r.start, r.end > last ? last : r.end, db.holidays).length;
        byType[r.type] += n;
        perTeam[u.teamId] = (perTeam[u.teamId] ?? 0) + n;
        total += n;
    }
    const rel = db.reqs.filter((r) => userOf(db, r.userId)?.teamId && teamIds.includes(userOf(db, r.userId).teamId));
    const dec = rel.filter((r) => r.status === 'approved' || r.status === 'rejected');
    const cap = mem.length * wd.length;
    return {
        byType,
        perTeam,
        total,
        wd: wd.length,
        rate: cap ? (total / cap) * 100 : 0,
        acceptance: dec.length ? (dec.filter((r) => r.status === 'approved').length / dec.length) * 100 : 0,
        decided: dec.length,
        conflicts: rel.filter((r) => r.conflicts?.length).length + 0,
        mem,
    };
}
/* ---------- données initiales ---------- */
const uid = (() => {
    let i = 100;
    return () => `x${++i}`;
})();
export const newId = uid;
export function seed() {
    const t0 = Date.now() - 864e5 * 30;
    const mk = (id, name, role, balance, seniority, teamId) => ({
        id,
        name,
        email: `${name.toLowerCase().replace(/[éè]/g, 'e')}@entreprise.tn`,
        role,
        teamId,
        balance,
        seniority,
        hash: '$2b$12$' + btoa(name + 'x').padEnd(53, 'k').slice(0, 53),
    });
    const users = [
        mk('omar', 'Omar', 'hr', 0, 10, null),
        mk('nadia', 'Nadia', 'manager', 18, 8, 'support'),
        mk('lea', 'Léa', 'employee', 10, 2, 'support'),
        mk('karim', 'Karim', 'employee', 20, 6, 'support'),
        mk('sonia', 'Sonia', 'employee', 12, 3, 'support'),
        mk('paul', 'Paul', 'employee', 5, 1, 'support'),
    ];
    const hist = (id, userId, start, end) => ({
        id,
        userId,
        type: 'paid',
        start,
        end,
        days: 5,
        status: 'approved',
        createdAt: t0,
        decidedBy: 'nadia',
        historical: true,
    });
    return {
        users,
        teams: [{ id: 'support', name: 'Support', minStaff: 4 }],
        holidays: [
            { id: 'h1', date: '2027-07-25', label: 'Fête de la République', kind: 'fixed' },
            { id: 'h2', date: '2027-08-13', label: 'Fête de la Femme', kind: 'fixed' },
        ],
        reqs: [hist('r1', 'karim', '2026-08-10', '2026-08-14'), hist('r2', 'paul', '2026-08-17', '2026-08-21')],
        logs: [
            { id: 'l1', at: t0, actorId: 'omar', action: 'Création', detail: 'Équipe Support (effectif minimal : 4)' },
            { id: 'l2', at: t0, actorId: 'omar', action: 'Création', detail: 'Comptes employés et jours fériés 2027' },
        ],
        mails: [],
        conflictCount: 0,
    };
}
