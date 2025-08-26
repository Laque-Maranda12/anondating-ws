/* Simple 1-to-1 matchmaking WebSocket server (no persistence)
Protocol (JSON lines):
Client -> Server:
  {type:"hello", userId:string, name:string}
  {type:"find"}
  {type:"message", text:string}
Server -> Client:
  {type:"matched", peerId, peerName}
  {type:"message", senderId, senderName, text, timestamp}
  {type:"peer_left"}
*/
const WebSocket = require('ws');
const http = require('http');

const port = process.env.PORT || 8080;
const server = http.createServer();
const wss = new WebSocket.Server({ server });

/** @type {Map<WebSocket, {id:string,name:string,peer?:WebSocket,queued:boolean}>} */
const clients = new Map();
let queue = [];

function send(ws, obj) {
  if (ws.readyState === WebSocket.OPEN) {
    ws.send(JSON.stringify(obj));
  }
}

function pair(a, b) {
  if (!a || !b || a === b) return;
  a.peer = b;
  b.peer = a;
  a.queued = b.queued = false;
  send(a, { type: 'matched', peerId: b.id, peerName: b.name || 'Собеседник' });
  send(b, { type: 'matched', peerId: a.id, peerName: a.name || 'Собеседник' });
}

wss.on('connection', (ws) => {
  clients.set(ws, { id: Math.random().toString(36).slice(2), name: 'Гость', queued: false });

  ws.on('message', (data) => {
    let msg = {};
    try { msg = JSON.parse(data.toString()); } catch {}
    const state = clients.get(ws);
    if (!state) return;

    if (msg.type === 'hello') {
      state.id = msg.userId || state.id;
      state.name = msg.name || state.name;
      return;
    }

    if (msg.type === 'find') {
      if (state.peer) return; // already paired
      if (!state.queued) {
        state.queued = true;
        queue.push(ws);
        // try to match
        while (queue.length >= 2) {
          const a = queue.shift();
          const b = queue.shift();
          if (a && b && clients.has(a) && clients.has(b)) {
            pair(clients.get(a), clients.get(b));
            break;
          }
        }
      }
      return;
    }

    if (msg.type === 'message') {
      const peer = state.peer;
      if (peer && clients.has(peer)) {
        const now = Date.now();
        send(peer, { type: 'message', senderId: state.id, senderName: state.name, text: msg.text || '', timestamp: now });
        // echo back to sender to display own message immediately
        send(ws, { type: 'message', senderId: state.id, senderName: state.name, text: msg.text || '', timestamp: now });
      }
      return;
    }
  });

  function cleanup(ws) {
    const st = clients.get(ws);
    if (!st) return;
    // remove from queue
    if (st.queued) {
      queue = queue.filter(x => x !== ws);
    }
    // notify peer
    if (st.peer && clients.has(st.peer)) {
      send(st.peer, { type: 'peer_left' });
      clients.get(st.peer).peer = undefined;
    }
    clients.delete(ws);
  }

  ws.on('close', () => cleanup(ws));
  ws.on('error', () => cleanup(ws));
});

server.listen(port, () => {
  console.log('WebSocket server listening on :', port);
});
