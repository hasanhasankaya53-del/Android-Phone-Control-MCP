import { createServer } from 'node:http';
import { toNodeHandler } from '@modelcontextprotocol/node';
import { createApp } from './app.js';

const env = process.env;
const publicUrl = env.PUBLIC_URL || env.RENDER_EXTERNAL_URL;
if (!publicUrl || !/^https:\/\/|^http:\/\/(localhost|127\.0\.0\.1)/.test(publicUrl)) {
  throw new Error('PUBLIC_URL https:// ile başlamalı (veya http://127.0.0.1 test için)');
}
const pairCode = env.PAIR_CODE || undefined;
const app = createApp({
  publicUrl,
  secret: env.SERVER_SECRET,
  claudeCode: env.CLAUDE_CODE,
  chatgptCode: env.CHATGPT_CODE,
  pairCode,
  generation: env.TOKEN_GENERATION || '1',
  pairWindowMs: Number(env.PAIR_WINDOW_MS || 600_000),
});
const host = env.HOST || '127.0.0.1';
const port = Number(env.PORT || 3000);
createServer(toNodeHandler(app)).listen(port, host, () => {
  console.log(`Hazır: ${publicUrl}/mcp (dinleme: ${host}:${port})`);
  if (pairCode) console.log('Eşleştirme penceresi açık (~10 dk, tek kullanımlık kod).');
});
