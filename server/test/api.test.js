// Run "npm run schema:local" and "npm run dev" first.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { dayOf, weekOf, points, DAY } from '../src/score.js';

const BASE = process.env.BASE ?? 'http://127.0.0.1:8787';
const call = async (method, path, data, token) => {
  const res = await fetch(BASE + path, {
    method,
    headers: token ? { authorization: `Bearer ${token}` } : {},
    body: data && JSON.stringify(data),
  });
  return { status: res.status, body: await res.json() };
};

test('weeks start on Saturday, Tehran time', () => {
  const saturday = Date.parse('2026-12-25T20:30:00Z'); // 00:00 of Saturday 26 December in Tehran
  assert.equal(weekOf(dayOf(saturday)), dayOf(saturday));
  assert.equal(weekOf(dayOf(saturday - 1)), dayOf(saturday) - 7);
  assert.equal(points(0, [3, 1]), 110);
  assert.equal(points(2, []), 50);
});

test('register, score once, cap, board, delete', async () => {
  assert.equal((await call('POST', '/register', { nickname: '<b>' })).status, 400);
  const { status, body: me } = await call('POST', '/register', { nickname: 'آزمایشی', avatar: 3 });
  assert.equal(status, 201);
  const now = Date.now();
  const wake = { startedAt: now - 1000, snoozes: 0, levels: [2] };
  assert.equal((await call('POST', '/wakes', { wakes: [wake] }, 'f'.repeat(64))).status, 401);
  assert.equal((await call('POST', '/wakes', { wakes: [wake] }, me.token)).body.accepted, 1);
  assert.equal((await call('POST', '/wakes', { wakes: [wake] }, me.token)).body.accepted, 0);
  const more = [1, 2, 3].map((i) => ({ ...wake, startedAt: wake.startedAt - i }));
  more.push({ ...wake, startedAt: now + DAY }, { ...wake, startedAt: now - 30 * DAY });
  const sameDay = dayOf(now - 1000) === dayOf(now - 1003);
  if (sameDay) assert.equal((await call('POST', '/wakes', { wakes: more }, me.token)).body.accepted, 1);
  const board = (await call('GET', '/board', undefined, me.token)).body;
  assert.equal(board.me.score, sameDay ? 180 : board.me.score);
  assert.ok(board.top.some((p) => p.id === me.id));
  assert.equal((await call('GET', `/players/${me.id}`)).body.xp, board.me.score);
  assert.equal((await call('DELETE', '/me', undefined, me.token)).status, 200);
  assert.equal((await call('GET', `/players/${me.id}`)).status, 404);
});

test('oversized UTF-8 input is rejected before registration', async () => {
  const data = { nickname: 'test', padding: '\u0627'.repeat(4200) };
  assert.equal((await call('POST', '/register', data)).status, 400);
});
