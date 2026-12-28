import { createServer } from 'node:http';
import { toNodeHandler } from '@modelcontextprotocol/node';
import { createApp } from './app.js';

const env = process.env;
const publicUrl = env.PUBLIC_URL || env.RENDER_EXTERNAL_URL;
if (!publicUrl || !/^https:\/\/|^http:\/\/(localhost|127\.0\.0\.1)/.test(publicUrl)) {
  throw new Error('PUBLIC_URL https:// ile başlamalı');
}
const app = createApp({
  publicUrl, secret: env.SERVER_SECRET, claudeCode: env.CLAUDE_CODE, chatgptCode: env.CHATGPT_CODE,
  pairCode: env.PAIR_CODE, generation: env.TOKEN_GENERATION || '1',
});
createServer(toNodeHandler(app)).listen(Number(env.PORT || 3000), env.HOST || '0.0.0.0', () => console.log(`Hazır: ${publicUrl}/mcp`));
