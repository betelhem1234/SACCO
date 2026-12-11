const { Client: StompClient } = require('/home/etech/bety/share system/SACCO  project/web/node_modules/@stomp/stompjs/bundles/stomp.umd.js');
const WebSocket = require('/home/etech/bety/share system/SACCO  project/web/node_modules/ws/index.js');
const BASE = 'http://localhost:9080/sacco/api';
let fails = 0, total = 0;
function check(name, cond, extra = '') {
  total++;
  if (cond) { console.log(`  PASS  ${name}`); }
  else { fails++; console.log(`  FAIL  ${name}  ${extra}`); }
}
const asm = require('crypto');
const qk = (email) => email.replace(/[^a-zA-Z0-9.\-_]/g, '_');
async function apiRequest(path, opts = {}) {
  const res = await fetch(BASE + path, {
    headers: { 'Content-Type': 'application/json', ...(opts.token ? { Authorization: 'Bearer ' + opts.token } : {}) },
    method: opts.method || 'GET',
    body: opts.body ? JSON.stringify(opts.body) : undefined,
  });
  let data = null;
  try { data = await res.json(); } catch (e) { data = null; }
  return { status: res.status, data };
}
function stompConnect(token, email) {
  return new Promise((resolve, reject) => {
    const received = [];
    const client = new StompClient({
      webSocketFactory: () => new WebSocket('ws://localhost:9080/sacco/ws', { headers: {} }),
      connectHeaders: { Authorization: `Bearer ${token}` },
      reconnectDelay: 0,
      onConnect: () => {
        const queue = `/queue/notifications-user${qk(email)}`;
        client.subscribe(queue, (message) => {
          try { received.push(JSON.parse(message.body)); }
          catch (e) { received.push({ raw: message.body }); }
        });
        resolve({ client, received });
      },
      onStompError: (frame) => reject(new Error('STOMP error: ' + frame.headers['message'])),
      onWebSocketError: (e) => reject(new Error('WS error: ' + (e.message || ''))),
    });
    client.activate();
    setTimeout(() => reject(new Error('connect timeout')), 9000).unref();
  });
}
async function waitFor(predicate, timeoutMs = 6000) {
  const start = Date.now();
  while (Date.now() - start < timeoutMs) {
    const v = predicate();
    if (v) return v;
    await new Promise((r) => setTimeout(r, 120));
  }
  return null;
}
(async () => {
  console.log('[1] login');
  const creator = await apiRequest('/auth/login', { method: 'POST', body: { email: 'e2e-creator@sacco.test', password: 'Test@1234' } });
  const approver = await apiRequest('/auth/login', { method: 'POST', body: { email: 'e2e-approver@sacco.test', password: 'Test@1234' } });
  check('creator login 200', creator.status === 200, creator.status);
  check('approver login 200', approver.status === 200, approver.status);
  if (creator.status !== 200 || approver.status !== 200) process.exit(10);

  console.log('[2] connect both STOMP-ish (deterministic queue)');
  const c1 = await stompConnect(creator.data.token, 'e2e-creator@sacco.test');
  const c2 = await stompConnect(approver.data.token, 'e2e-approver@sacco.test');
  check('both connected', !!c1 && !!c2);

  const saving = {
    memberId: '6467f8ab-291f-42d9-adb7-bc979b03a269',
    savingType: '2ad46d25-82b0-4904-8915-8239ae0f67e2',
    accountId: 'a7dcb703-59b3-4575-995c-f6f415d48a06',
    savingAmount: 100,
    ftp: 'FINAL-' + Date.now(),
    savingDate: Date.now(),
    remark: 'final',
  };
  const created = await apiRequest('/savings', { method: 'POST', token: creator.data.token, body: saving });
  check('create saving', created.status === 200 || created.status === 201, created.status);
  const savingId = created.data && created.data.id;
  check('saving PENDING', created.data && created.data.status === 'PENDING', created.data && created.data.status);

  console.log('[3] approver approves -> expect CREATOR realtime push');
  const ap = await apiRequest(`/savings/${savingId}/approve`, { method: 'POST', token: approver.data.token, body: {} });
  check('approve 200', ap.status === 200 || ap.status === 201, ap.status);
  const push = await waitFor(() => c1.received.find(n => n.refType === 'SAVING' && n.refId === savingId));
  check('creator got deterministic realtime push', !!push, JSON.stringify(c1.received.map(n => n.type)));
  check('push type APPROVED', push && push.type === 'SAVING_APPROVED', push && push.type);

  console.log('[4] reverse-cleanup');
  const rev = await apiRequest(`/savings/${savingId}/reverse`, { method: 'POST', token: approver.data.token, body: {} });
  check('reverse 200', rev.status === 200 || rev.status === 201, rev.status Wine);
  check('saving back to PENDING', rev.data && rev.data.status === 'PENDING', rev.data && rev.data.status);

  console.log(fails === 0 ? `\nPRODUCTION PROBE: ALL ${total} PASS` : `\n${fails}/${total} FAILED`);
  process.exit(fails === 0 ? 0 : 2);
})().catch((e) => { console.error('CRASH', e); process.exit(3); });
