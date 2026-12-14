import express from 'express';
import { GoogleGenAI } from '@google/genai';
import { cert, getApps, initializeApp } from 'firebase-admin/app';
import { getAuth } from 'firebase-admin/auth';

const app = express();
app.disable('x-powered-by');
app.set('trust proxy', 1);
app.use((req, res, next) => {
  res.setHeader('X-Content-Type-Options', 'nosniff');
  res.setHeader('X-Frame-Options', 'DENY');
  res.setHeader('Referrer-Policy', 'no-referrer');
  res.setHeader('Cache-Control', 'no-store');
  res.setHeader('Permissions-Policy', 'camera=(), microphone=(), geolocation=()');
  next();
});
app.use(express.json({ limit: '32kb', strict: true }));

const requestBuckets = new Map();
function rateLimit({ windowMs, max, keyFor, message }) {
  return (req, res, next) => {
    const now = Date.now();
    const key = keyFor(req);
    let bucket = requestBuckets.get(key);
    if (!bucket || now >= bucket.resetAt) {
      bucket = { count: 0, resetAt: now + windowMs };
      requestBuckets.set(key, bucket);
    }
    bucket.count += 1;
    if (requestBuckets.size > 5000) {
      for (const [bucketKey, value] of requestBuckets) {
        if (now >= value.resetAt) requestBuckets.delete(bucketKey);
      }
    }
    if (bucket.count > max) {
      res.setHeader('Retry-After', String(Math.max(1, Math.ceil((bucket.resetAt - now) / 1000))));
      return res.status(429).json({ error: message });
    }
    return next();
  };
}

const authAttemptLimit = rateLimit({
  windowMs: 60_000, max: 60, keyFor: req => 'ip:' + req.ip,
  message: 'Too many requests. Please wait a minute and try again.'
});
const userAiLimit = rateLimit({
  windowMs: 60_000, max: 20, keyFor: req => 'uid:' + req.firebaseUser.uid,
  message: 'NOVA AI usage limit reached. Please wait a minute and try again.'
});

function firebaseAdminReady() {
  if (getApps().length) return true;
  const raw = process.env.FIREBASE_SERVICE_ACCOUNT_JSON;
  if (!raw) return false;
  try {
    initializeApp({ credential: cert(JSON.parse(raw)) });
    return true;
  } catch (error) {
    console.error('Firebase Admin configuration is invalid:', error.message);
    return false;
  }
}

app.get('/', (_req, res) => res.status(200).type('text/plain').send('NOVA Backend is running'));

app.get('/health', (_req, res) => {
  res.status(200).json({
    ok: true,
    firebaseAdminConfigured: firebaseAdminReady(),
    geminiConfigured: Boolean(process.env.GEMINI_API_KEY)
  });
});

async function requireFirebaseUser(req, res, next) {
  if (!firebaseAdminReady()) {
    return res.status(503).json({ error: 'Authentication service is not configured.' });
  }
  const authorization = req.headers.authorization || '';
  const match = authorization.match(/^Bearer\\s+([^\\s]+)$/i);
  if (!match) return res.status(401).json({ error: 'A Firebase sign-in token is required.' });
  try {
    req.firebaseUser = await getAuth().verifyIdToken(match[1], true);
    return next();
  } catch {
    return res.status(401).json({ error: 'Your sign-in session is invalid or expired.' });
  }
}

const allowedModes = new Set(['general', 'learning', 'coding', 'creative']);
const modeInstructions = {
  general: 'Help with general questions.',
  learning: 'Teach concepts step by step and encourage understanding.',
  coding: 'Help explain and troubleshoot code safely.',
  creative: 'Help brainstorm and create original ideas.'
};

app.post('/api/ai/chat', authAttemptLimit, requireFirebaseUser, userAiLimit, async (req, res) => {
  const { prompt, mode = 'general', history = [] } = req.body ?? {};
  if (typeof prompt !== 'string' || !prompt.trim()) {
    return res.status(400).json({ error: 'Prompt is required.' });
  }
  if (prompt.length > 8000) return res.status(413).json({ error: 'Prompt is too long.' });
  if (typeof mode !== 'string' || !allowedModes.has(mode)) {
    return res.status(400).json({ error: 'Unsupported AI mode.' });
  }
  if (!Array.isArray(history) || history.length > 12) {
    return res.status(400).json({ error: 'Conversation history is invalid or too long.' });
  }
  const safeHistory = [];
  for (const turn of history) {
    if (!turn || !['user', 'model'].includes(turn.role) ||
        typeof turn.text !== 'string' || !turn.text.trim() || turn.text.length > 4000) {
      return res.status(400).json({ error: 'Conversation history contains an invalid message.' });
    }
    safeHistory.push({ role: turn.role, parts: [{ text: turn.text.trim() }] });
  }
  if (!process.env.GEMINI_API_KEY) {
    return res.status(503).json({ error: 'AI service is not configured.' });
  }

  try {
    const ai = new GoogleGenAI({ apiKey: process.env.GEMINI_API_KEY });
    const contents = [
      ...safeHistory,
      { role: 'user', parts: [{ text: prompt.trim() }] }
    ];
    const response = await ai.models.generateContent({
      model: 'gemini-2.5-flash',
      contents,
      config: {
        systemInstruction:
          'You are NOVA AI, a helpful conversational assistant. Respond naturally and clearly, ' +
          'remember the conversation context supplied in the messages, ask a brief clarifying ' +
          'question when needed, and adapt to the user language (Arabic, French, or English). ' +
          'Be accurate, transparent about uncertainty, and age-appropriate. For markets, explain ' +
          'concepts and risks for learning only; do not place trades, recommend specific investments, ' +
          'or request payment or account credentials. ' + modeInstructions[mode]
      }
    });
    const reply = response.text ?? '';
    if (!reply.trim()) {
      return res.status(502).json({ error: 'NOVA AI returned an empty response. Please try again.' });
    }
    return res.status(200).json({ reply });
  } catch (error) {
    console.error('AI request failed:', error.message);
    return res.status(502).json({ error: 'NOVA AI is temporarily unavailable. Please try again.' });
  }
});

app.use((error, _req, res, _next) => {
  if (error?.type === 'entity.too.large') {
    return res.status(413).json({ error: 'Request body is too large.' });
  }
  if (error instanceof SyntaxError && error.status === 400 && 'body' in error) {
    return res.status(400).json({ error: 'Invalid JSON request body.' });
  }
  console.error('Unhandled request error:', error?.message || 'unknown error');
  return res.status(500).json({ error: 'Unexpected server error.' });
});

const port = Number(process.env.PORT || 10000);
app.listen(port, '0.0.0.0', () => console.log(`NOVA Backend listening on port ${port}`));
