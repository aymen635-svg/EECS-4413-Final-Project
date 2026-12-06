import http from 'k6/http';
import { check, sleep } from 'k6';
import { Counter } from 'k6/metrics';

const BASE = __ENV.BASE_URL || 'http://localhost:8080';
const JSON_HEADERS = { 'Content-Type': 'application/json' };

const created = new Counter('reservations_created');
const conflicts = new Counter('reservations_conflict');
const hotWins = new Counter('hot_slot_success');
const hotLosses = new Counter('hot_slot_conflict');
const unexpected = new Counter('unexpected_errors');

export const options = {
  scenarios: {
    // Realistic mix: browse machines, try to book random slots
    browse_and_book: {
      executor: 'ramping-vus', exec: 'browseAndBook', startVUs: 0,
      stages: [{ duration: '20s', target: 20 }, { duration: '40s', target: 50 }, { duration: '10s', target: 0 }],
    },
    // Worst case: 30 customers fight for the very same machine and slot at once
    hot_slot: { executor: 'per-vu-iterations', exec: 'hotSlot', vus: 30, iterations: 1, maxDuration: '60s' },
  },
  thresholds: {
    'http_req_duration{name:create_reservation}': ['p(95)<1000'],
    'http_req_duration{name:list_machines}': ['p(95)<300'],
    checks: ['rate>0.99'],
    hot_slot_success: ['count==1'],     // double booking would make this > 1
    unexpected_errors: ['count==0'],
  },
};

function isoLocal(date) { return date.toISOString().slice(0, 19); }

function slot(daysAhead, minuteOfDay, minutes) {
  const day = new Date(Date.now() + daysAhead * 86400000);
  day.setUTCHours(0, 0, 0, 0);
  const start = new Date(day.getTime() + minuteOfDay * 60000);
  return [isoLocal(start), isoLocal(new Date(start.getTime() + minutes * 60000))];
}

export function setup() {
  const res = http.get(`${BASE}/api/machines`);
  const available = res.json().filter((m) => m.status === 'AVAILABLE');
  if (available.length === 0) throw new Error('Need at least one AVAILABLE machine');
  const [hotStart, hotEnd] = slot(40 + Math.floor(Math.random() * 3000), 600, 60);  // random day: re-runnable
  return { machines: available, hotMachine: available[0].id, hotStart, hotEnd, fireAt: Date.now() + 10000 };
}

function newSession(prefix) {
  const email = `${prefix}-${__VU}-${Date.now()}@load.test`;
  const reg = http.post(`${BASE}/api/auth/register`,
    JSON.stringify({ name: 'Load', email, password: 'password123' }), { headers: JSON_HEADERS, tags: { name: 'register' } });
  check(reg, { registered: (r) => r.status === 201 });
  const login = http.post(`${BASE}/api/auth/login`,
    JSON.stringify({ email, password: 'password123' }), { headers: JSON_HEADERS, tags: { name: 'login' } });
  check(login, { 'logged in': (r) => r.status === 200 });
}

function reserve(machineId, start, end, tag) {
  return http.post(`${BASE}/api/reservations`, JSON.stringify({ machineId, startTime: start, endTime: end }),
    { headers: JSON_HEADERS, tags: { name: tag }, responseCallback: http.expectedStatuses(201, 409) });
}

let signedIn = false;   // per-VU: sign in once, reuse the session cookie

export function browseAndBook(data) {
  if (!signedIn) { newSession('b'); signedIn = true; }

  const list = http.get(`${BASE}/api/machines`, { tags: { name: 'list_machines' } });
  check(list, { 'machines 200': (r) => r.status === 200 });

  const machine = data.machines[Math.floor(Math.random() * data.machines.length)];
  const [start, end] = slot(1 + Math.floor(Math.random() * 60), (8 + Math.floor(Math.random() * 12)) * 60, 60);
  const res = reserve(machine.id, start, end, 'create_reservation');

  if (res.status === 201) created.add(1);
  else if (res.status === 409) conflicts.add(1);
  else unexpected.add(1);
  check(res, { 'booked or rejected cleanly': (r) => r.status === 201 || r.status === 409 });
  sleep(0.5 + Math.random());
}

export function hotSlot(data) {
  newSession('h');
  const wait = (data.fireAt - Date.now()) / 1000;   // line everyone up at the same instant
  if (wait > 0) sleep(wait);

  const res = reserve(data.hotMachine, data.hotStart, data.hotEnd, 'hot_slot');
  if (res.status === 201) hotWins.add(1);
  else if (res.status === 409) hotLosses.add(1);
  else unexpected.add(1);
}