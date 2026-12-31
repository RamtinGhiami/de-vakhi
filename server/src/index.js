import { DAY, WAKES_PER_DAY, dayOf, weekOf, points } from './score.js';

const AVATARS = 12;
const MAX_AGE = 8 * DAY;
const AHEAD = 10 * 60_000;

const json = (body, status = 200, headers = {}) =>
  Response.json(body, { status, headers: { 'cache-control': 'no-store', ...headers } });
const fail = (status, error) => json({ error }, status);

async function hash(token) {
  const bytes = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(token));
  return [...new Uint8Array(bytes)].map((b) => b.toString(16).padStart(2, '0')).join('');
}

async function body(request) {
  const limit = 8192;
  if (!request.body || Number(request.headers.get('content-length')) > limit) return null;
  const reader = request.body.getReader();
  const bytes = new Uint8Array(limit);
  let length = 0;
  try {
    while (true) {
      const { done, value } = await reader.read();
      if (done) break;
      if (length + value.byteLength > limit) {
        await reader.cancel();
        return null;
      }
      bytes.set(value, length);
      length += value.byteLength;
    }
    const value = JSON.parse(new TextDecoder('utf-8', { fatal: true }).decode(bytes.subarray(0, length)));
    return value && typeof value === 'object' ? value : null;
  } catch {
    return null;
  } finally {
    reader.releaseLock();
  }
}

/** 2 to 20 letters, digits, spaces, half-spaces or _ . - in any alphabet. */
function nickname(value) {
  if (typeof value !== 'string') return null;
  const name = value.normalize('NFC').trim().replace(/ +/g, ' ');
  return /^[\p{L}\p{M}\p{N} _.\-\u200c]{2,20}$/u.test(name) && /[\p{L}\p{N}]/u.test(name) ? name : null;
}

const avatar = (value) => (Number.isInteger(value) && value >= 0 && value < AVATARS ? value : 0);

async function player(request, env) {
  const token = request.headers.get('authorization')?.match(/^Bearer ([a-f0-9]{64})$/)?.[1];
  if (!token) return null;
  return env.DB.prepare('SELECT id, nickname, avatar, hidden FROM players WHERE token_hash = ?')
    .bind(await hash(token))
    .first();
}

async function register(request, env) {
  const ip = request.headers.get('cf-connecting-ip') ?? 'local';
  if (env.SIGNUPS && !(await env.SIGNUPS.limit({ key: ip })).success) return fail(429, 'slow');
  const data = await body(request);
  const name = nickname(data?.nickname);
  if (!name) return fail(400, 'nickname');
  const token = [...crypto.getRandomValues(new Uint8Array(32))]
    .map((b) => b.toString(16).padStart(2, '0'))
    .join('');
  const row = await env.DB.prepare(
    'INSERT INTO players (token_hash, nickname, avatar, created_at) VALUES (?, ?, ?, ?) RETURNING id',
  )
    .bind(await hash(token), name, avatar(data.avatar), Date.now())
    .first();
  return json({ id: row.id, token }, 201);
}

/** The phone sends what happened and the score is worked out here, never taken from the phone. */
async function submit(request, env, me) {
  const data = await body(request);
  if (!Array.isArray(data?.wakes) || data.wakes.length > 20) return fail(400, 'wakes');
  const now = Date.now();
  let accepted = 0;
  for (const wake of data.wakes) {
    const at = wake?.startedAt;
    const levels = wake?.levels;
    if (!Number.isSafeInteger(at) || at > now + AHEAD || at < now - MAX_AGE) continue;
    if (!Number.isInteger(wake.snoozes) || wake.snoozes < 0) continue;
    if (!Array.isArray(levels) || !levels.every((l) => l === 1 || l === 2 || l === 3)) continue;
    const day = dayOf(at);
    const week = weekOf(day);
    const score = points(wake.snoozes, levels);
    // One transaction. changes() is 0 for a repeat or past the daily cap, so nothing is added then.
    const [inserted] = await env.DB.batch([
      env.DB.prepare(
        `INSERT OR IGNORE INTO wakes (player_id, started_at, day, week, points)
         SELECT ?1, ?2, ?3, ?4, ?5
         WHERE (SELECT COUNT(*) FROM wakes WHERE player_id = ?1 AND day = ?3) < ?6`,
      ).bind(me.id, at, day, week, score, WAKES_PER_DAY),
      env.DB.prepare(
        `INSERT INTO weekly (week, player_id, score, wakes) SELECT ?1, ?2, ?3, 1 WHERE changes() = 1
         ON CONFLICT (week, player_id) DO UPDATE SET score = score + excluded.score, wakes = wakes + 1`,
      ).bind(week, me.id, score),
      env.DB.prepare('UPDATE players SET xp = xp + ?1, wakes = wakes + 1 WHERE id = ?2 AND changes() = 1')
        .bind(score, me.id),
    ]);
    accepted += inserted.meta.changes;
  }
  return json({ accepted });
}

async function board(request, env) {
  const week = weekOf(dayOf(Date.now()));
  const { results: top } = await env.DB.prepare(
    `SELECT p.id, p.nickname, p.avatar, w.score, w.wakes FROM weekly w JOIN players p ON p.id = w.player_id
     WHERE w.week = ? AND p.hidden = 0 ORDER BY w.score DESC, w.player_id LIMIT 50`,
  )
    .bind(week)
    .all();
  const me = await player(request, env);
  let mine = null;
  if (me && !me.hidden) {
    const row = await env.DB.prepare('SELECT score, wakes FROM weekly WHERE week = ? AND player_id = ?')
      .bind(week, me.id)
      .first();
    if (row) {
      const above = await env.DB.prepare('SELECT COUNT(*) AS n FROM weekly w JOIN players p ON p.id = w.player_id WHERE w.week = ? AND w.score > ? AND p.hidden = 0')
        .bind(week, row.score)
        .first();
      mine = { id: me.id, rank: above.n + 1, ...row };
    }
  }
  return json({ week, top, me: mine });
}

async function profile(env, id) {
  const row = await env.DB.prepare(
    `SELECT id, nickname, avatar, xp, wakes, created_at AS since,
       COALESCE((SELECT MAX(score) FROM weekly WHERE player_id = players.id), 0) AS bestWeek,
       COALESCE((SELECT score FROM weekly WHERE player_id = players.id AND week = ?2), 0) AS weekScore
     FROM players WHERE id = ?1 AND hidden = 0`,
  )
    .bind(id, weekOf(dayOf(Date.now())))
    .first();
  return row ? json(row) : fail(404, 'none');
}

export default {
  async fetch(request, env) {
    const { pathname } = new URL(request.url);
    const route = `${request.method} ${pathname}`;
    if (route === 'POST /register') return register(request, env);
    if (route === 'GET /board') return board(request, env);
    const id = pathname.match(/^\/players\/(\d{1,12})$/)?.[1];
    if (request.method === 'GET' && id) return profile(env, Number(id));

    const me = await player(request, env);
    if (route === 'POST /wakes') return me && !me.hidden ? submit(request, env, me) : fail(401, 'token');
    if (route === 'PATCH /me') {
      if (!me) return fail(401, 'token');
      const data = await body(request);
      const name = nickname(data?.nickname);
      if (!name) return fail(400, 'nickname');
      await env.DB.prepare('UPDATE players SET nickname = ?, avatar = ? WHERE id = ?')
        .bind(name, avatar(data.avatar), me.id)
        .run();
      return json({ id: me.id });
    }
    if (route === 'DELETE /me') {
      if (!me) return fail(401, 'token');
      await env.DB.batch(
        ['DELETE FROM wakes WHERE player_id = ?', 'DELETE FROM weekly WHERE player_id = ?', 'DELETE FROM players WHERE id = ?']
          .map((sql) => env.DB.prepare(sql).bind(me.id)),
      );
      return json({});
    }
    return fail(404, 'none');
  },
};
