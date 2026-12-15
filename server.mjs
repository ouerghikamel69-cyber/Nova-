import express from 'express';
import { GoogleGenAI } from '@google/genai';
import { cert, getApps, initializeApp } from 'firebase-admin/app';
import { getAuth } from 'firebase-admin/auth';
import { getFirestore, FieldValue } from 'firebase-admin/firestore';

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
    const serviceAccount = JSON.parse(raw);
    // Convert escaped PEM newlines from Render environment variables.
    if (typeof serviceAccount.private_key === 'string') {
      serviceAccount.private_key = serviceAccount.private_key.replace(/\\n/g, '\n');
    }
    if (!serviceAccount.project_id || !serviceAccount.client_email || !serviceAccount.private_key) {
      throw new Error('Service account JSON is missing project_id, client_email or private_key.');
    }
    const configuredProject = process.env.FIREBASE_PROJECT_ID;
    if (configuredProject && configuredProject !== serviceAccount.project_id) {
      throw new Error('FIREBASE_PROJECT_ID does not match the service account project_id.');
    }
    initializeApp({
      credential: cert(serviceAccount),
      projectId: serviceAccount.project_id
    });
    return true;
  } catch (error) {
    console.error('Firebase Admin configuration is invalid:', String(error?.message || 'unknown').slice(0, 240));
    return false;
  }
}

app.get('/', (_req, res) => res.status(200).type('text/plain').send('NOVA Backend is running'));

app.get('/health', (_req, res) => {
  res.status(200).json({
    ok: true,
    firebaseAdminConfigured: firebaseAdminReady(),
    geminiConfigured: Boolean(process.env.GEMINI_API_KEY),
    openaiImageConfigured: Boolean(process.env.OPENAI_API_KEY),
    aiModel: 'gemini-3.5-flash-lite'
  });
});

async function requireFirebaseUser(req, res, next) {
  if (!firebaseAdminReady()) {
    return res.status(503).json({ error: 'Authentication service is not configured.' });
  }
  const authorization = req.headers.authorization || '';
  const bearerMatch = authorization.match(/^Bearer\s+([^\s]+)$/i);
  // Some mobile network stacks or intermediaries may omit Authorization.
  // Accept the dedicated Firebase token header as a verified fallback.
  const fallbackToken = String(req.headers['x-firebase-id-token'] || '').trim();
  const token = bearerMatch?.[1] || fallbackToken;
  if (!token) return res.status(401).json({ error: 'A Firebase sign-in token is required.' });
  try {
    // Verify the signed Firebase ID token and expiry. Avoid the extra
    // revocation lookup here, which requires additional IAM permissions.
    req.firebaseUser = await getAuth().verifyIdToken(token);
    return next();
  } catch (error) {
    // Log only the Firebase error code/message; never log the bearer token.
    console.error('Firebase ID token verification failed:', JSON.stringify({
      code: error?.code || null,
      message: String(error?.message || 'unknown').slice(0, 240)
    }));
    return res.status(401).json({ error: 'Firebase sign-in could not be verified. Please sign out and sign in again.' });
  }
}


const socialPostLimit = rateLimit({
  windowMs: 60_000, max: 12, keyFor: req => 'social:' + req.firebaseUser.uid,
  message: 'You are posting too quickly. Please wait before trying again.'
});

function cleanText(value, maxLength = 1200) {
  return typeof value === 'string' ? value.trim().slice(0, maxLength) : '';
}

app.get('/api/social/posts', authAttemptLimit, requireFirebaseUser, async (req, res) => {
  try {
    const snapshot = await getFirestore().collection('nova_posts')
      .orderBy('createdAt', 'desc').limit(50).get();
    const posts = snapshot.docs.map(doc => {
      const data = doc.data();
      const likes = Array.isArray(data.likes) ? data.likes : [];
      return {
        id: doc.id,
        author: cleanText(data.author, 48) || 'NOVA member',
        text: cleanText(data.text),
        createdAt: data.createdAt?.toMillis?.() ?? null,
        likes: likes.length,
        liked: likes.includes(req.firebaseUser.uid),
        mine: data.uid === req.firebaseUser.uid
      };
    });
    return res.json({ posts });
  } catch (error) {
    console.error('Social feed read failed:', JSON.stringify({
      code: error?.code || null,
      message: String(error?.message || 'unknown').slice(0, 240)
    }));
    return res.status(503).json({ error: 'NOVA Social could not access Firestore. The Firebase service-account credentials and Firestore project permissions must be checked by the project owner.' });
  }
});

app.post('/api/social/posts', authAttemptLimit, requireFirebaseUser, socialPostLimit, async (req, res) => {
  const text = cleanText(req.body?.text);
  if (!text || text.length < 1) return res.status(400).json({ error: 'Write a post before publishing.' });
  if (typeof req.body?.text !== 'string' || req.body.text.trim().length > 1200) {
    return res.status(400).json({ error: 'Posts must be 1–1200 characters.' });
  }
  try {
    const user = req.firebaseUser;
    const author = cleanText(user.name, 48) || cleanText(user.email?.split('@')[0], 48) || 'NOVA member';
    const doc = await getFirestore().collection('nova_posts').add({
      uid: user.uid, author, text, likes: [], createdAt: FieldValue.serverTimestamp()
    });
    return res.status(201).json({ id: doc.id, author, text, likes: 0, liked: false, mine: true });
  } catch (error) {
    console.error('Social post create failed:', error.message);
    return res.status(503).json({ error: 'Could not publish right now. Please try again later.' });
  }
});

app.post('/api/social/posts/:postId/like', authAttemptLimit, requireFirebaseUser, async (req, res) => {
  const postId = cleanText(req.params.postId, 128);
  if (!/^[A-Za-z0-9_-]{10,128}$/.test(postId)) return res.status(400).json({ error: 'Invalid post.' });
  try {
    const db = getFirestore();
    const ref = db.collection('nova_posts').doc(postId);
    const liked = await db.runTransaction(async transaction => {
      const snapshot = await transaction.get(ref);
      if (!snapshot.exists) throw new Error('POST_NOT_FOUND');
      const likes = Array.isArray(snapshot.data().likes) ? snapshot.data().likes : [];
      const alreadyLiked = likes.includes(req.firebaseUser.uid);
      transaction.update(ref, {
        likes: alreadyLiked
          ? FieldValue.arrayRemove(req.firebaseUser.uid)
          : FieldValue.arrayUnion(req.firebaseUser.uid)
      });
      return !alreadyLiked;
    });
    return res.json({ liked });
  } catch (error) {
    if (error.message === 'POST_NOT_FOUND') return res.status(404).json({ error: 'Post not found.' });
    console.error('Social like failed:', error.message);
    return res.status(503).json({ error: 'Could not update the like. Please try again.' });
  }
});

app.get('/api/social/posts/:postId/comments', authAttemptLimit, requireFirebaseUser, async (req, res) => {
  const postId = cleanText(req.params.postId, 128);
  if (!/^[A-Za-z0-9_-]{10,128}$/.test(postId)) return res.status(400).json({ error: 'Invalid post.' });
  try {
    const db = getFirestore();
    const post = await db.collection('nova_posts').doc(postId).get();
    if (!post.exists) return res.status(404).json({ error: 'Post not found.' });
    const snapshot = await db.collection('nova_posts').doc(postId).collection('comments')
      .orderBy('createdAt', 'asc').limit(100).get();
    return res.json({ comments: snapshot.docs.map(doc => ({
      id: doc.id, author: cleanText(doc.data().author, 48) || 'NOVA member',
      text: cleanText(doc.data().text, 600), createdAt: doc.data().createdAt?.toMillis?.() ?? null
    })) });
  } catch (error) {
    console.error('Social comments read failed:', error.message);
    return res.status(503).json({ error: 'Comments are temporarily unavailable.' });
  }
});

app.post('/api/social/posts/:postId/comments', authAttemptLimit, requireFirebaseUser, async (req, res) => {
  const postId = cleanText(req.params.postId, 128);
  const text = cleanText(req.body?.text, 600);
  if (!/^[A-Za-z0-9_-]{10,128}$/.test(postId)) return res.status(400).json({ error: 'Invalid post.' });
  if (!text) return res.status(400).json({ error: 'Write a comment first.' });
  try {
    const db = getFirestore();
    const postRef = db.collection('nova_posts').doc(postId);
    const post = await postRef.get();
    if (!post.exists) return res.status(404).json({ error: 'Post not found.' });
    const user = req.firebaseUser;
    const author = cleanText(user.name, 48) || cleanText(user.email?.split('@')[0], 48) || 'NOVA member';
    const doc = await postRef.collection('comments').add({
      uid: user.uid, author, text, createdAt: FieldValue.serverTimestamp()
    });
    return res.status(201).json({ id: doc.id, author, text });
  } catch (error) {
    console.error('Social comment create failed:', error.message);
    return res.status(503).json({ error: 'Could not publish your comment. Please try again.' });
  }
});

app.get('/api/store/products', (_req, res) => {
  return res.json({ products: [
    { id: 'nova-theme', name: 'NOVA Theme Pack', category: 'Personalization', description: 'A coordinated set of NOVA-inspired interface themes.', price: 0, currency: 'USD' },
    { id: 'creator-icons', name: 'Creator Icons', category: 'Design', description: 'A collection of clean icons for creative projects.', price: 0, currency: 'USD' },
    { id: 'study-planner', name: 'Study Planner', category: 'Learning', description: 'A simple planner for lessons, tasks and revision.', price: 0, currency: 'USD' },
    { id: 'wallpaper-set', name: 'Wallpaper Set', category: 'Personalization', description: 'Digital wallpapers for compatible devices.', price: 0, currency: 'USD' },
    { id: 'focus-pack', name: 'Focus Pack', category: 'Learning', description: 'A collection of focus prompts and study checklists.', price: 0, currency: 'USD' },
    { id: 'social-kit', name: 'Social Creator Kit', category: 'Design', description: 'Post layout ideas and reusable creator templates.', price: 0, currency: 'USD' }
  ] });
});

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
  if (!Array.isArray(history) || history.length > 8) {
    return res.status(400).json({ error: 'Conversation history is invalid or too long.' });
  }
  const safeHistory = [];
  for (const turn of history) {
    if (!turn || !['user', 'model'].includes(turn.role) ||
        typeof turn.text !== 'string' || !turn.text.trim() || turn.text.length > 2000) {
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
      model: 'gemini-3.5-flash-lite',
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
    console.error('AI request failed:', JSON.stringify({ name: error?.name || 'Error', status: error?.status || error?.error?.code || null, message: String(error?.message || 'unknown').slice(0, 400) }));
    return res.status(502).json({ error: 'NOVA AI is temporarily unavailable. Please try again.' });
  }
});


const artVisionLimit = rateLimit({
  windowMs: 60_000, max: 3, keyFor: req => 'artvision:' + req.firebaseUser.uid,
  message: 'ArtVision limit reached. Please wait a minute before generating another image.'
});

app.post('/api/artvision/generate', authAttemptLimit, requireFirebaseUser, artVisionLimit, async (req, res) => {
  const prompt = cleanText(req.body?.prompt, 1800);
  const style = cleanText(req.body?.style, 32);
  const allowedStyles = new Set(['Cinematic', 'Anime', 'Realistic']);
  if (!prompt || prompt.length < 3) return res.status(400).json({ error: 'Describe the image first (3–1800 characters).' });
  if (typeof req.body?.prompt !== 'string' || req.body.prompt.trim().length > 1800) {
    return res.status(400).json({ error: 'Image prompts must be 3–1800 characters.' });
  }
  if (!allowedStyles.has(style)) return res.status(400).json({ error: 'Choose a supported visual style.' });
  if (!process.env.OPENAI_API_KEY) return res.status(503).json({ error: 'ArtVision needs an OpenAI API key configured by the account owner.' });

  try {
    const openAiResponse = await fetch('https://api.openai.com/v1/images/generations', {
      method: 'POST',
      headers: {
        Authorization: 'Bearer ' + process.env.OPENAI_API_KEY,
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({
        model: 'gpt-image-2.5-sunburst',
        prompt: 'Create one original image. Visual style: ' + style + '. User description: ' + prompt,
        size: '1024x1024'
      }),
      signal: AbortSignal.timeout(120000)
    });
    const payload = await openAiResponse.json().catch(() => ({}));
    if (!openAiResponse.ok) {
      console.error('ArtVision OpenAI request failed:', JSON.stringify({
        status: openAiResponse.status,
        code: payload?.error?.code || null,
        type: payload?.error?.type || null
      }));
      if (openAiResponse.status === 429) {
        return res.status(429).json({ error: 'ArtVision is temporarily at its image-generation limit. Please wait and try later; the project owner may need to review API usage and quota.' });
      }
      return res.status(502).json({ error: openAiResponse.status === 401 || openAiResponse.status === 403
        ? 'OpenAI image access is not enabled for this server account.'
        : 'ArtVision could not generate this image right now. Check API access and try again.' });
    }
    const imageBase64 = payload?.data?.[0]?.b64_json;
    if (typeof imageBase64 !== 'string' || !imageBase64.length) {
      return res.status(502).json({ error: 'OpenAI did not return an image. Please try a different description.' });
    }
    return res.status(200).json({ imageBase64, mimeType: 'image/png', model: 'gpt-image-2.5-sunburst' });
  } catch (error) {
    console.error('ArtVision generation failed:', JSON.stringify({
      name: error?.name || 'Error',
      message: String(error?.message || 'unknown').slice(0, 200)
    }));
    return res.status(502).json({ error: 'ArtVision could not reach the image service. Please try again later.' });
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
