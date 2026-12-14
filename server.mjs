import express from 'express';
import { GoogleGenAI } from '@google/genai';
import { cert, getApps, initializeApp } from 'firebase-admin/app';
import { getAuth } from 'firebase-admin/auth';

const app = express();
app.disable('x-powered-by');
app.use(express.json({ limit: '32kb' }));

// Firebase Admin credentials must be stored as a private Render environment variable.
// Never put the service-account JSON in GitHub or in the Android app.
function firebaseAdminReady() {
  if (getApps().length) return true;
  const raw = process.env.FIREBASE_SERVICE_ACCOUNT_JSON;
  if (!raw) return false;
  try {
    const serviceAccount = JSON.parse(raw);
    initializeApp({ credential: cert(serviceAccount) });
    return true;
  } catch (error) {
    console.error('Firebase Admin configuration is invalid:', error.message);
    return false;
  }
}

app.get('/', (_req, res) => {
  res.status(200).send('NOVA Backend is running');
});

app.get('/health', (_req, res) => {
  const firebaseAdminConfigured = firebaseAdminReady();
  const geminiConfigured = Boolean(process.env.GEMINI_API_KEY);
  res.status(200).json({
    ok: true,
    firebaseAdminConfigured,
    geminiConfigured
  });
});

// Verify Firebase ID tokens on all private API routes.
async function requireFirebaseUser(req, res, next) {
  if (!firebaseAdminReady()) {
    return res.status(503).json({ error: 'Authentication service is not configured.' });
  }

  const authorization = req.headers.authorization || '';
  const match = authorization.match(/^Bearer\\s+(.+)$/i);
  if (!match) {
    return res.status(401).json({ error: 'A Firebase sign-in token is required.' });
  }

  try {
    req.firebaseUser = await getAuth().verifyIdToken(match[1], true);
    return next();
  } catch {
    return res.status(401).json({ error: 'Your sign-in session is invalid or expired.' });
  }
}

app.post('/api/ai/chat', requireFirebaseUser, async (req, res) => {
  const { prompt, mode = 'general' } = req.body ?? {};

  if (typeof prompt !== 'string' || !prompt.trim()) {
    return res.status(400).json({ error: 'Prompt is required.' });
  }
  if (prompt.length > 8000) {
    return res.status(413).json({ error: 'Prompt is too long.' });
  }
  if (!process.env.GEMINI_API_KEY) {
    return res.status(503).json({ error: 'AI service is not configured.' });
  }

  try {
    const ai = new GoogleGenAI({ apiKey: process.env.GEMINI_API_KEY });
    const response = await ai.models.generateContent({
      model: 'gemini-2.5-flash',
      contents: prompt.trim(),
      config: {
        systemInstruction:
          'You are NOVA AI. Give concise, accurate, age-appropriate educational help. ' +
          'For markets, explain concepts and risks for learning only; do not place trades, ' +
          'recommend specific investments, or request payment or account credentials. ' +
          'Mode: ' + String(mode).slice(0, 40)
      }
    });
    return res.json({ reply: response.text ?? '' });
  } catch (error) {
    console.error('AI request failed:', error.message);
    return res.status(502).json({ error: 'AI service request failed.' });
  }
});

const port = Number(process.env.PORT || 10000);
app.listen(port, '0.0.0.0', () => {
  console.log(`NOVA Backend listening on port ${port}`);
});
