import express from 'express';
import { GoogleGenAI } from '@google/genai';
import { cert, getApps, initializeApp } from 'firebase-admin/app';
import { getAuth } from 'firebase-admin/auth';
import { getFirestore, FieldValue, Timestamp } from 'firebase-admin/firestore';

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

// Server-enforced NOVA plan and daily usage. Plus is granted only through
// Firebase Admin custom claims after a trusted payment-verification flow;
// never accept a plan name or balance from the Android client.
function novaPlanFor(user) {
  const expiresAt = Number(user?.novaPlanExpiresAt || 0);
  const plusActive = user?.novaPlan === 'plus' && (!expiresAt || expiresAt > Math.floor(Date.now() / 1000));
  return plusActive ? 'plus' : 'free';
}
const NOVA_DAILY_LIMITS = {
  free: { ai: 40, artvision: 2, framegen: 0 },
  plus: { ai: 300, artvision: 20, framegen: 5 }
};
function utcDayKey() {
  return new Date().toISOString().slice(0, 10);
}
async function readNovaEntitlements(user) {
  const plan = novaPlanFor(user);
  const day = utcDayKey();
  const ref = getFirestore().collection('nova_usage').doc(user.uid + '_' + day);
  const snap = await ref.get();
  const usage = snap.exists ? snap.data() : {};
  return {
    plan, day, limits: NOVA_DAILY_LIMITS[plan],
    usage: { ai: Number(usage.ai || 0), artvision: Number(usage.artvision || 0), framegen: Number(usage.framegen || 0) },
    sparks: 0
  };
}
function requireNovaQuota(feature) {
  return async (req, res, next) => {
    try {
      const plan = novaPlanFor(req.firebaseUser);
      const limit = NOVA_DAILY_LIMITS[plan][feature] || 0;
      const day = utcDayKey();
      const ref = getFirestore().collection('nova_usage').doc(req.firebaseUser.uid + '_' + day);
      const result = await getFirestore().runTransaction(async tx => {
        const snap = await tx.get(ref);
        const data = snap.exists ? snap.data() : {};
        const used = Number(data[feature] || 0);
        if (used >= limit) return { allowed: false, used, limit };
        tx.set(ref, { day, [feature]: used + 1, updatedAt: FieldValue.serverTimestamp() }, { merge: true });
        return { allowed: true, used: used + 1, limit };
      });
      if (!result.allowed) {
        return res.status(429).json({
          error: feature === 'ai' ? 'Your daily NOVA AI limit has been reached.' :
            feature === 'artvision' ? 'Your daily ArtVision limit has been reached.' :
            'FrameGen is not enabled for this account yet.',
          code: 'NOVA_DAILY_LIMIT', feature, plan, used: result.used, limit: result.limit
        });
      }
      req.novaQuota = { feature, ...result, plan, day };
      return next();
    } catch (error) {
      console.error('NOVA quota check failed:', JSON.stringify({ code: error?.code || null, message: String(error?.message || 'unknown').slice(0, 180) }));
      return res.status(503).json({ error: 'NOVA usage service is temporarily unavailable.' });
    }
  };
}

function firebaseAdminReady() {
  if (getApps().length) return true;
  const rawJson = process.env.FIREBASE_SERVICE_ACCOUNT_JSON || process.env.FIREBASE_SERVICE_ACCOUNT;
  const rawBase64 = process.env.FIREBASE_SERVICE_ACCOUNT_BASE64;
  if (!rawJson && !rawBase64) return false;
  try {
    // Accept either a raw JSON service-account value or an explicitly base64-encoded value.
    const raw = rawJson || Buffer.from(rawBase64, 'base64').toString('utf8');
    const serviceAccount = JSON.parse(raw.trim());
    if (typeof serviceAccount.private_key === 'string') {
      serviceAccount.private_key = serviceAccount.private_key.replace(/\\n/g, '\n');
    }
    const configuredProject = process.env.FIREBASE_PROJECT_ID?.trim();
    const accountProject = serviceAccount.project_id || configuredProject;
    if (!accountProject || !serviceAccount.client_email || !serviceAccount.private_key) {
      throw new Error('Service account JSON must include client_email and private_key; project_id or FIREBASE_PROJECT_ID is also required.');
    }
    if (configuredProject && serviceAccount.project_id && configuredProject !== serviceAccount.project_id) {
      throw new Error('FIREBASE_PROJECT_ID does not match the service account project_id.');
    }
    initializeApp({
      credential: cert({ ...serviceAccount, project_id: accountProject }),
      projectId: accountProject
    });
    return true;
  } catch (error) {
    console.error('Firebase Admin configuration is invalid:', String(error?.message || 'unknown').slice(0, 240));
    return false;
  }
}

app.get('/', (_req, res) => res.status(200).type('text/plain').send('NOVA Backend is running'));

app.get('/health', async (_req, res) => {
  const adminConfigured = firebaseAdminReady();
  let firestoreReachable = false;
  let firestoreErrorCode = null;
  if (adminConfigured) {
    try {
      await getFirestore().collection('nova_health_checks').limit(1).get();
      firestoreReachable = true;
    } catch (error) {
      firestoreErrorCode = String(error?.code || error?.status || 'UNKNOWN');
      console.error('Firestore health check failed:', JSON.stringify({
        code: firestoreErrorCode,
        message: String(error?.message || 'unknown').slice(0, 200)
      }));
    }
  }
  res.status(200).json({
    ok: true,
    firebaseAdminConfigured: adminConfigured,
    firebaseCredentialSource: process.env.FIREBASE_SERVICE_ACCOUNT_JSON ? 'FIREBASE_SERVICE_ACCOUNT_JSON' :
      process.env.FIREBASE_SERVICE_ACCOUNT ? 'FIREBASE_SERVICE_ACCOUNT' :
      process.env.FIREBASE_SERVICE_ACCOUNT_BASE64 ? 'FIREBASE_SERVICE_ACCOUNT_BASE64' : null,
    firebaseProjectConfigured: Boolean(process.env.FIREBASE_PROJECT_ID),
    firestoreReachable,
    firestoreErrorCode,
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
    const db = getFirestore();
    let followingIds = [];
    if (req.query.feed === 'following') {
      const follows = await db.collection('nova_follows').where('followerUid', '==', req.firebaseUser.uid).limit(100).get();
      followingIds = follows.docs.map(doc => doc.data().followingUid).filter(Boolean);
    }
    const snapshot = await db.collection('nova_posts').orderBy('createdAt', 'desc').limit(100).get();
    const posts = snapshot.docs.filter(doc => req.query.feed !== 'following' ||
      doc.data().uid === req.firebaseUser.uid || followingIds.includes(doc.data().uid)).slice(0, 50).map(doc => {
      const data = doc.data();
      const likes = Array.isArray(data.likes) ? data.likes : [];
      return { id: doc.id, author: cleanText(data.author, 48) || 'NOVA member',
        text: cleanText(data.text), createdAt: data.createdAt?.toMillis?.() ?? null,
        likes: likes.length, liked: likes.includes(req.firebaseUser.uid), mine: data.uid === req.firebaseUser.uid };
    });
    return res.json({ posts });
  } catch (error) {
    console.error('Social feed read failed:', JSON.stringify({ code: error?.code || null, message: String(error?.message || 'unknown').slice(0, 240) }));
    return res.status(503).json({ error: 'NOVA Social could not access Firestore. Check the Firebase service-account credentials and Firestore project permissions.' });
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
    if (liked) {
      try {
        const post = await getFirestore().collection('nova_posts').doc(postId).get();
        if (post.exists) await notifySocial(getFirestore(), post.data().uid, {
          type: 'like', actorUid: req.firebaseUser.uid,
          actorName: socialDisplayName(req.firebaseUser), text: 'liked your post.'
        });
      } catch (notificationError) {
        console.error('Social like notification failed:', notificationError.message);
      }
    }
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
    await notifySocial(db, post.data().uid, {
      type: 'comment', actorUid: user.uid, actorName: author, text: 'commented on your post.'
    });
    return res.status(201).json({ id: doc.id, author, text });
  } catch (error) {
    console.error('Social comment create failed:', error.message);
    return res.status(503).json({ error: 'Could not publish your comment. Please try again.' });
  }
});


function socialDisplayName(user) {
  return cleanText(user?.name, 48) || cleanText(user?.email?.split('@')[0], 48) || 'NOVA member';
}
async function notifySocial(db, recipientUid, payload) {
  if (!recipientUid || recipientUid === payload.actorUid) return;
  await db.collection('nova_notifications').doc(recipientUid).collection('items').add({
    ...payload, createdAt: FieldValue.serverTimestamp(), read: false
  });
}
async function seedSocialGroups(collectionName, defaults) {
  const db = getFirestore();
  await Promise.all(defaults.map(item => db.collection(collectionName).doc(item.id).set({
    name: item.name, description: item.description, updatedAt: FieldValue.serverTimestamp()
  }, { merge: true })));
  const snapshot = await db.collection(collectionName).orderBy('name').limit(50).get();
  return snapshot.docs.map(doc => ({ id: doc.id, ...doc.data() }));
}
const defaultCommunities = [
  { id: 'creative-lab', name: 'Creative Lab', description: 'Share original art, design ideas and creative projects.' },
  { id: 'tech-talk', name: 'Tech Talk', description: 'Discuss technology, apps and beginner-friendly coding.' },
  { id: 'study-hub', name: 'Study Hub', description: 'Learn together, exchange study tips and celebrate progress.' }
];
const defaultSpaces = [
  { id: 'daily-ideas', name: 'Daily Ideas', description: 'A calm space for sharing one positive idea each day.' },
  { id: 'maker-space', name: 'Maker Space', description: 'Build projects, ask questions and show what you create.' },
  { id: 'language-corner', name: 'Language Corner', description: 'Practice languages respectfully with other learners.' }
];

app.get('/api/social/profile', authAttemptLimit, requireFirebaseUser, async (req, res) => {
  try {
    const db = getFirestore(), user = req.firebaseUser, ref = db.collection('nova_users').doc(user.uid);
    const snap = await ref.get(), existing = snap.exists ? snap.data() : {};
    const profile = { uid: user.uid, displayName: cleanText(existing.displayName, 48) || socialDisplayName(user), bio: cleanText(existing.bio, 160) };
    if (!snap.exists) await ref.set({ ...profile, createdAt: FieldValue.serverTimestamp(), updatedAt: FieldValue.serverTimestamp() });
    const [followers, following] = await Promise.all([
      db.collection('nova_follows').where('followingUid', '==', user.uid).limit(500).get(),
      db.collection('nova_follows').where('followerUid', '==', user.uid).limit(500).get()
    ]);
    return res.json({ profile, followers: followers.size, following: following.size });
  } catch (error) {
    console.error('Social profile read failed:', error.message);
    return res.status(503).json({ error: 'Profile service is temporarily unavailable.' });
  }
});

app.patch('/api/social/profile', authAttemptLimit, requireFirebaseUser, async (req, res) => {
  const displayName = cleanText(req.body?.displayName, 48), bio = cleanText(req.body?.bio, 160);
  if (!displayName) return res.status(400).json({ error: 'Display name is required.' });
  if (typeof req.body?.displayName !== 'string' || req.body.displayName.trim().length > 48 ||
      typeof req.body?.bio !== 'string' || req.body.bio.length > 160) {
    return res.status(400).json({ error: 'Profile fields exceed their allowed length.' });
  }
  try {
    const db = getFirestore();
    await db.collection('nova_users').doc(req.firebaseUser.uid).set({
      uid: req.firebaseUser.uid, displayName, bio, updatedAt: FieldValue.serverTimestamp()
    }, { merge: true });
    const posts = await db.collection('nova_posts').where('uid', '==', req.firebaseUser.uid).limit(100).get();
    if (!posts.empty) {
      const batch = db.batch();
      posts.docs.forEach(doc => batch.update(doc.ref, { author: displayName }));
      await batch.commit();
    }
    return res.json({ profile: { uid: req.firebaseUser.uid, displayName, bio } });
  } catch (error) {
    console.error('Social profile update failed:', error.message);
    return res.status(503).json({ error: 'Could not update your profile right now.' });
  }
});

app.get('/api/social/users', authAttemptLimit, requireFirebaseUser, async (req, res) => {
  const query = cleanText(req.query.q, 40);
  if (query.length < 2) return res.json({ users: [] });
  try {
    const db = getFirestore();
    const snap = await db.collection('nova_users').orderBy('displayName').startAt(query).endAt(query + '\uf8ff').limit(20).get();
    const users = await Promise.all(snap.docs.filter(doc => doc.id !== req.firebaseUser.uid).map(async doc => {
      const data = doc.data(), follow = await db.collection('nova_follows').doc(req.firebaseUser.uid + '_' + doc.id).get();
      return { uid: doc.id, displayName: cleanText(data.displayName, 48) || 'NOVA member',
        bio: cleanText(data.bio, 160), following: follow.exists };
    }));
    return res.json({ users });
  } catch (error) {
    console.error('Social user search failed:', error.message);
    return res.status(503).json({ error: 'User search is temporarily unavailable.' });
  }
});

app.post('/api/social/users/:uid/follow', authAttemptLimit, requireFirebaseUser, async (req, res) => {
  const targetUid = cleanText(req.params.uid, 128), currentUid = req.firebaseUser.uid;
  if (!targetUid || targetUid === currentUid || !/^[A-Za-z0-9:_-]{1,128}$/.test(targetUid))
    return res.status(400).json({ error: 'Invalid user.' });
  try {
    const db = getFirestore(), ref = db.collection('nova_follows').doc(currentUid + '_' + targetUid);
    const following = await db.runTransaction(async tx => {
      const existing = await tx.get(ref);
      if (existing.exists) { tx.delete(ref); return false; }
      tx.set(ref, { followerUid: currentUid, followingUid: targetUid, createdAt: FieldValue.serverTimestamp() });
      return true;
    });
    if (following) await notifySocial(db, targetUid, {
      type: 'follow', actorUid: currentUid, actorName: socialDisplayName(req.firebaseUser), text: 'started following you.'
    });
    return res.json({ following });
  } catch (error) {
    console.error('Social follow failed:', error.message);
    return res.status(503).json({ error: 'Could not update follow status.' });
  }
});

app.get('/api/social/communities', authAttemptLimit, requireFirebaseUser, async (req, res) => {
  try {
    const communities = await seedSocialGroups('nova_communities', defaultCommunities), db = getFirestore();
    const memberships = await db.collection('nova_community_members').where('uid', '==', req.firebaseUser.uid).limit(100).get();
    const joined = new Set(memberships.docs.map(doc => doc.data().communityId));
    return res.json({ communities: communities.map(item => ({ ...item, joined: joined.has(item.id) })) });
  } catch (error) {
    console.error('Social communities read failed:', error.message);
    return res.status(503).json({ error: 'Communities are temporarily unavailable.' });
  }
});
app.post('/api/social/communities/:id/join', authAttemptLimit, requireFirebaseUser, async (req, res) => {
  const id = cleanText(req.params.id, 64);
  if (!/^[a-z0-9-]{2,64}$/.test(id)) return res.status(400).json({ error: 'Invalid community.' });
  try {
    const db = getFirestore(), ref = db.collection('nova_community_members').doc(id + '_' + req.firebaseUser.uid);
    const joined = await db.runTransaction(async tx => {
      const snap = await tx.get(ref);
      if (snap.exists) { tx.delete(ref); return false; }
      tx.set(ref, { communityId: id, uid: req.firebaseUser.uid, createdAt: FieldValue.serverTimestamp() });
      return true;
    });
    return res.json({ joined });
  } catch (error) {
    console.error('Social community membership failed:', error.message);
    return res.status(503).json({ error: 'Could not update community membership.' });
  }
});

app.get('/api/social/spaces', authAttemptLimit, requireFirebaseUser, async (req, res) => {
  try {
    const spaces = await seedSocialGroups('nova_spaces', defaultSpaces), db = getFirestore();
    const memberships = await db.collection('nova_space_members').where('uid', '==', req.firebaseUser.uid).limit(100).get();
    const joined = new Set(memberships.docs.map(doc => doc.data().spaceId));
    return res.json({ spaces: spaces.map(item => ({ ...item, joined: joined.has(item.id) })) });
  } catch (error) {
    console.error('Social spaces read failed:', error.message);
    return res.status(503).json({ error: 'Spaces are temporarily unavailable.' });
  }
});
app.post('/api/social/spaces/:id/join', authAttemptLimit, requireFirebaseUser, async (req, res) => {
  const id = cleanText(req.params.id, 64);
  if (!/^[a-z0-9-]{2,64}$/.test(id)) return res.status(400).json({ error: 'Invalid space.' });
  try {
    const db = getFirestore(), ref = db.collection('nova_space_members').doc(id + '_' + req.firebaseUser.uid);
    const joined = await db.runTransaction(async tx => {
      const snap = await tx.get(ref);
      if (snap.exists) { tx.delete(ref); return false; }
      tx.set(ref, { spaceId: id, uid: req.firebaseUser.uid, createdAt: FieldValue.serverTimestamp() });
      return true;
    });
    return res.json({ joined });
  } catch (error) {
    console.error('Social space membership failed:', error.message);
    return res.status(503).json({ error: 'Could not update space membership.' });
  }
});

app.get('/api/social/notifications', authAttemptLimit, requireFirebaseUser, async (req, res) => {
  try {
    const snap = await getFirestore().collection('nova_notifications').doc(req.firebaseUser.uid)
      .collection('items').orderBy('createdAt', 'desc').limit(40).get();
    return res.json({ notifications: snap.docs.map(doc => ({
      id: doc.id, type: doc.data().type || 'activity', actorName: cleanText(doc.data().actorName, 48) || 'NOVA member',
      text: cleanText(doc.data().text, 180), createdAt: doc.data().createdAt?.toMillis?.() ?? null,
      read: Boolean(doc.data().read)
    })) });
  } catch (error) {
    console.error('Social notifications read failed:', error.message);
    return res.status(503).json({ error: 'Notifications are temporarily unavailable.' });
  }
});
app.post('/api/social/notifications/read', authAttemptLimit, requireFirebaseUser, async (req, res) => {
  try {
    const db = getFirestore(), snap = await db.collection('nova_notifications').doc(req.firebaseUser.uid)
      .collection('items').where('read', '==', false).limit(100).get();
    const batch = db.batch();
    snap.docs.forEach(doc => batch.update(doc.ref, { read: true }));
    if (!snap.empty) await batch.commit();
    return res.json({ updated: snap.size });
  } catch (error) {
    console.error('Social notifications update failed:', error.message);
    return res.status(503).json({ error: 'Could not update notifications.' });
  }
});

app.get('/api/social/stories', authAttemptLimit, requireFirebaseUser, async (_req, res) => {
  try {
    const now = Timestamp.now();
    const snap = await getFirestore().collection('nova_stories')
      .where('expiresAt', '>', now).orderBy('expiresAt').limit(60).get();
    return res.json({ stories: snap.docs.map(doc => ({
      id: doc.id, author: cleanText(doc.data().author, 48) || 'NOVA member',
      text: cleanText(doc.data().text, 240),
      createdAt: doc.data().createdAt?.toMillis?.() ?? null
    })) });
  } catch (error) {
    console.error('Social stories read failed:', error.message);
    return res.status(503).json({ error: 'Stories are temporarily unavailable.' });
  }
});
app.post('/api/social/stories', authAttemptLimit, requireFirebaseUser, socialPostLimit, async (req, res) => {
  const text = cleanText(req.body?.text, 240);
  if (!text) return res.status(400).json({ error: 'Write a story first.' });
  if (typeof req.body?.text !== 'string' || req.body.text.trim().length > 240)
    return res.status(400).json({ error: 'Stories must be 1–240 characters.' });
  try {
    const user = req.firebaseUser, author = socialDisplayName(user);
    const doc = await getFirestore().collection('nova_stories').add({
      uid: user.uid, author, text, createdAt: FieldValue.serverTimestamp(),
      expiresAt: Timestamp.fromMillis(Date.now() + 24 * 60 * 60 * 1000)
    });
    return res.status(201).json({ id: doc.id, author, text });
  } catch (error) {
    console.error('Social story create failed:', error.message);
    return res.status(503).json({ error: 'Could not publish your story.' });
  }
});


function novaConversationId(uidA, uidB) {
  return [uidA, uidB].sort().join('__');
}
function novaConversationMember(conversation, uid) {
  return Array.isArray(conversation?.participants) && conversation.participants.includes(uid);
}

// Direct-message inbox. Conversation membership is always checked server-side.
app.get('/api/social/messages', authAttemptLimit, requireFirebaseUser, async (req, res) => {
  try {
    const uid = req.firebaseUser.uid, db = getFirestore();
    const snap = await db.collection('nova_conversations').where('participants', 'array-contains', uid)
      .orderBy('updatedAt', 'desc').limit(40).get();
    const conversations = await Promise.all(snap.docs.map(async doc => {
      const data = doc.data(), otherUid = (data.participants || []).find(id => id !== uid);
      const other = otherUid ? await db.collection('nova_users').doc(otherUid).get() : null;
      const last = data.lastMessage || {};
      return { id: doc.id, otherUid, otherName: cleanText(other?.data()?.displayName, 48) || 'NOVA member',
        lastText: cleanText(last.text, 500), updatedAt: data.updatedAt?.toMillis?.() ?? null,
        unread: Number(data.unread?.[uid] || 0) };
    }));
    return res.json({ conversations });
  } catch (error) {
    console.error('Direct-message inbox failed:', error.message);
    return res.status(503).json({ error: 'Messages are temporarily unavailable.' });
  }
});

app.get('/api/social/messages/:otherUid', authAttemptLimit, requireFirebaseUser, async (req, res) => {
  const uid = req.firebaseUser.uid, otherUid = cleanText(req.params.otherUid, 128);
  if (!otherUid || otherUid === uid || !/^[A-Za-z0-9:_-]{1,128}$/.test(otherUid))
    return res.status(400).json({ error: 'Invalid conversation.' });
  try {
    const db = getFirestore(), conversationId = novaConversationId(uid, otherUid);
    const conversation = await db.collection('nova_conversations').doc(conversationId).get();
    if (conversation.exists && !novaConversationMember(conversation.data(), uid))
      return res.status(403).json({ error: 'You are not a member of this conversation.' });
    const snap = await db.collection('nova_conversations').doc(conversationId).collection('messages')
      .orderBy('createdAt', 'asc').limit(100).get();
    await db.collection('nova_conversations').doc(conversationId).set({ unread: { [uid]: 0 } }, { merge: true });
    return res.json({ messages: snap.docs.map(doc => ({ id: doc.id, senderUid: doc.data().senderUid,
      text: cleanText(doc.data().text, 2000), createdAt: doc.data().createdAt?.toMillis?.() ?? null })) });
  } catch (error) {
    console.error('Direct-message history failed:', error.message);
    return res.status(503).json({ error: 'Could not load this conversation.' });
  }
});

app.post('/api/social/messages/:otherUid', authAttemptLimit, requireFirebaseUser, async (req, res) => {
  const uid = req.firebaseUser.uid, otherUid = cleanText(req.params.otherUid, 128);
  const text = cleanText(req.body?.text, 2000);
  if (!otherUid || otherUid === uid || !/^[A-Za-z0-9:_-]{1,128}$/.test(otherUid))
    return res.status(400).json({ error: 'Invalid recipient.' });
  if (!text || typeof req.body?.text !== 'string' || req.body.text.trim().length > 2000)
    return res.status(400).json({ error: 'Messages must contain 1–2000 characters.' });
  try {
    const db = getFirestore(), conversationId = novaConversationId(uid, otherUid);
    const conversationRef = db.collection('nova_conversations').doc(conversationId);
    const messageRef = conversationRef.collection('messages').doc();
    const author = socialDisplayName(req.firebaseUser);
    const rewardRef = db.collection('nova_social_rewards').doc(uid);
    const result = await db.runTransaction(async tx => {
      const conversationSnap = await tx.get(conversationRef);
      const conversation = conversationSnap.exists ? conversationSnap.data() : null;
      if (conversation && !novaConversationMember(conversation, uid))
        throw new Error('CONVERSATION_FORBIDDEN');
      const rewardSnap = await tx.get(rewardRef);
      const reward = rewardSnap.exists ? rewardSnap.data() : {};
      const sentCount = Number(reward.sentCount || 0) + 1;
      const earnedMilestones = Math.floor(sentCount / 50);
      const previousMilestones = Number(reward.earnedMilestones || 0);
      const newlyEarned = Math.max(0, earnedMilestones - previousMilestones);
      const points = Number(reward.points || 0) + newlyEarned * 10;
      tx.set(conversationRef, {
        participants: [uid, otherUid],
        lastMessage: { text, senderUid: uid, senderName: author },
        updatedAt: FieldValue.serverTimestamp(),
        unread: { [uid]: 0, [otherUid]: Number(conversation?.unread?.[otherUid] || 0) + 1 }
      }, { merge: true });
      tx.set(messageRef, { senderUid: uid, text, createdAt: FieldValue.serverTimestamp() });
      tx.set(rewardRef, { sentCount, earnedMilestones: earnedMilestones,
        points, updatedAt: FieldValue.serverTimestamp() }, { merge: true });
      return { points, sentCount, earned: newlyEarned * 10 };
    });
    await notifySocial(db, otherUid, { type: 'message', actorUid: uid, actorName: author,
      text: 'sent you a message.' });
    return res.status(201).json({ id: messageRef.id, text, senderUid: uid, ...result });
  } catch (error) {
    if (error.message === 'CONVERSATION_FORBIDDEN') return res.status(403).json({ error: 'Conversation access denied.' });
    console.error('Direct-message send failed:', error.message);
    return res.status(503).json({ error: 'Could not send your message. Please try again.' });
  }
});

app.get('/api/social/rewards', authAttemptLimit, requireFirebaseUser, async (req, res) => {
  try {
    const snap = await getFirestore().collection('nova_social_rewards').doc(req.firebaseUser.uid).get();
    const data = snap.exists ? snap.data() : {};
    return res.json({ name: 'Nova Sparks', symbol: 'NSP', points: Number(data.points || 0),
      sentCount: Number(data.sentCount || 0), messagesToNextReward: 50 - (Number(data.sentCount || 0) % 50),
      pointsPerMilestone: 10 });
  } catch (error) {
    console.error('Social rewards read failed:', error.message);
    return res.status(503).json({ error: 'Nova Sparks balance is temporarily unavailable.' });
  }
});


const callRateLimit = rateLimit({ windowMs: 60_000, max: 8, keyFor: req => 'calls:' + req.firebaseUser.uid });
const callPollLimit = rateLimit({ windowMs: 60_000, max: 120, keyFor: req => 'call-poll:' + req.firebaseUser.uid });
function callMember(call, uid) {
  return call && (call.callerUid === uid || call.calleeUid === uid);
}
function publicCall(doc, uid) {
  const c = doc.data();
  return { id: doc.id, callerUid: c.callerUid, calleeUid: c.calleeUid,
    callerName: c.callerName, calleeName: c.calleeName, callType: c.callType,
    status: c.status, createdAt: c.createdAt?.toMillis?.() ?? null,
    isCaller: c.callerUid === uid };
}

// Create an authenticated one-to-one call room. WebRTC media stays peer-to-peer;
// Firestore is used only for short-lived signaling messages.
app.post('/api/social/calls', authAttemptLimit, requireFirebaseUser, callRateLimit, async (req, res) => {
  const uid = req.firebaseUser.uid, calleeUid = cleanText(req.body?.calleeUid, 128);
  const callType = req.body?.callType === 'video' ? 'video' : 'audio';
  if (!calleeUid || uid === calleeUid || !/^[A-Za-z0-9:_-]{1,128}$/.test(calleeUid))
    return res.status(400).json({ error: 'Choose a valid NOVA Social user to call.' });
  try {
    const db = getFirestore(), ref = db.collection('nova_social_calls').doc();
    const callerName = socialDisplayName(req.firebaseUser);
    const recipient = await db.collection('nova_users').doc(calleeUid).get();
    if (!recipient.exists) return res.status(404).json({ error: 'NOVA user was not found.' });
    const calleeName = cleanText(recipient.data()?.displayName, 48) || 'NOVA member';
    await ref.create({ callerUid: uid, calleeUid, callerName, calleeName, callType,
      status: 'ringing', createdAt: FieldValue.serverTimestamp(),
      expiresAt: Timestamp.fromMillis(Date.now() + 2 * 60 * 1000),
      participants: [uid, calleeUid] });
    await notifySocial(db, calleeUid, { type: 'incoming_call', actorUid: uid,
      actorName: callerName, text: callType === 'video' ? 'is calling you (video).' : 'is calling you.' });
    return res.status(201).json({ call: { id: ref.id, calleeUid, calleeName, callType, status: 'ringing' } });
  } catch (error) {
    console.error('Call creation failed:', error.message);
    return res.status(503).json({ error: 'Could not start this call.' });
  }
});

app.get('/api/social/calls/config', authAttemptLimit, requireFirebaseUser, (req, res) => {
  const urls = String(process.env.NOVA_TURN_URLS || '').split(',').map(v => v.trim()).filter(Boolean);
  const iceServers = [{ urls: ['stun:stun.l.google.com:19302'] }];
  if (urls.length && process.env.NOVA_TURN_USERNAME && process.env.NOVA_TURN_CREDENTIAL) {
    iceServers.push({ urls, username: process.env.NOVA_TURN_USERNAME, credential: process.env.NOVA_TURN_CREDENTIAL });
  }
  return res.json({ iceServers, turnConfigured: iceServers.length > 1 });
});

app.get('/api/social/calls/incoming', requireFirebaseUser, callPollLimit, async (req, res) => {
  try {
    const db = getFirestore(), now = Timestamp.now();
    const snap = await db.collection('nova_social_calls').where('calleeUid', '==', req.firebaseUser.uid)
      .where('status', '==', 'ringing').limit(10).get();
    return res.json({ calls: snap.docs.filter(d => !d.data().expiresAt || d.data().expiresAt.toMillis() > now.toMillis())
      .map(d => publicCall(d, req.firebaseUser.uid)) });
  } catch (error) {
    console.error('Incoming calls lookup failed:', error.message);
    return res.status(503).json({ error: 'Could not check incoming calls.' });
  }
});

app.get('/api/social/calls/:callId', requireFirebaseUser, callPollLimit, async (req, res) => {
  try {
    const ref = getFirestore().collection('nova_social_calls').doc(cleanText(req.params.callId, 128));
    const snap = await ref.get();
    if (!snap.exists) return res.status(404).json({ error: 'Call not found.' });
    if (!callMember(snap.data(), req.firebaseUser.uid)) return res.status(403).json({ error: 'Call access denied.' });
    const data = snap.data();
    if (data.status === 'ringing' && data.expiresAt && data.expiresAt.toMillis() <= Date.now()) {
      await ref.update({ status: 'missed', endedAt: FieldValue.serverTimestamp() });
      data.status = 'missed';
    }
    const signals = await ref.collection('signals').limit(100).get();
    const pending = signals.docs.filter(d => d.data().toUid === req.firebaseUser.uid && !d.data().deliveredAt);
    const batch = getFirestore().batch();
    pending.forEach(d => batch.update(d.ref, { deliveredAt: FieldValue.serverTimestamp() }));
    if (pending.length) await batch.commit();
    const callView = publicCall(snap, req.firebaseUser.uid);
    callView.status = data.status;
    return res.json({ call: callView,
      signals: pending.map(d => ({ id: d.id, fromUid: d.data().fromUid, kind: d.data().kind, payload: d.data().payload })) });
  } catch (error) {
    console.error('Call state lookup failed:', error.message);
    return res.status(503).json({ error: 'Could not load call state.' });
  }
});

app.post('/api/social/calls/:callId/answer', authAttemptLimit, requireFirebaseUser, async (req, res) => {
  try {
    const ref = getFirestore().collection('nova_social_calls').doc(cleanText(req.params.callId, 128));
    const result = await getFirestore().runTransaction(async tx => {
      const snap = await tx.get(ref);
      if (!snap.exists) throw new Error('CALL_NOT_FOUND');
      const c = snap.data();
      if (c.calleeUid !== req.firebaseUser.uid) throw new Error('CALL_FORBIDDEN');
      if (c.status !== 'ringing' || (c.expiresAt && c.expiresAt.toMillis() <= Date.now())) throw new Error('CALL_NOT_RINGING');
      tx.update(ref, { status: 'accepted', answeredAt: FieldValue.serverTimestamp() });
      return true;
    });
    return res.json({ accepted: result });
  } catch (error) {
    const status = error.message === 'CALL_NOT_FOUND' ? 404 : error.message === 'CALL_FORBIDDEN' ? 403 : error.message === 'CALL_NOT_RINGING' ? 409 : 503;
    return res.status(status).json({ error: status === 503 ? 'Could not answer call.' : error.message });
  }
});

app.post('/api/social/calls/:callId/reject', authAttemptLimit, requireFirebaseUser, async (req, res) => {
  return finishSocialCall(req, res, 'rejected');
});
app.post('/api/social/calls/:callId/end', authAttemptLimit, requireFirebaseUser, async (req, res) => {
  return finishSocialCall(req, res, 'ended');
});
async function finishSocialCall(req, res, status) {
  try {
    const ref = getFirestore().collection('nova_social_calls').doc(cleanText(req.params.callId, 128));
    await getFirestore().runTransaction(async tx => {
      const snap = await tx.get(ref);
      if (!snap.exists) throw new Error('CALL_NOT_FOUND');
      if (!callMember(snap.data(), req.firebaseUser.uid)) throw new Error('CALL_FORBIDDEN');
      if (['ended', 'rejected', 'missed'].includes(snap.data().status)) return;
      tx.update(ref, { status, endedAt: FieldValue.serverTimestamp() });
    });
    return res.json({ status });
  } catch (error) {
    const code = error.message === 'CALL_NOT_FOUND' ? 404 : error.message === 'CALL_FORBIDDEN' ? 403 : 503;
    return res.status(code).json({ error: code === 503 ? 'Could not update call.' : error.message });
  }
}

app.post('/api/social/calls/:callId/signals', authAttemptLimit, requireFirebaseUser, callRateLimit, async (req, res) => {
  const kind = ['offer', 'answer', 'ice'].includes(req.body?.kind) ? req.body.kind : '';
  const payload = req.body?.payload;
  if (!kind || !payload || typeof payload !== 'object' || JSON.stringify(payload).length > 12000)
    return res.status(400).json({ error: 'Invalid WebRTC signaling payload.' });
  try {
    const db = getFirestore(), ref = db.collection('nova_social_calls').doc(cleanText(req.params.callId, 128));
    const snap = await ref.get();
    if (!snap.exists) return res.status(404).json({ error: 'Call not found.' });
    const call = snap.data(), uid = req.firebaseUser.uid;
    if (!callMember(call, uid)) return res.status(403).json({ error: 'Call access denied.' });
    if (!['ringing', 'accepted'].includes(call.status)) return res.status(409).json({ error: 'Call is no longer active.' });
    const toUid = call.callerUid === uid ? call.calleeUid : call.callerUid;
    await ref.collection('signals').add({ fromUid: uid, toUid, kind, payload,
      createdAt: FieldValue.serverTimestamp(), expiresAt: Timestamp.fromMillis(Date.now() + 10 * 60 * 1000) });
    return res.status(201).json({ queued: true });
  } catch (error) {
    console.error('WebRTC signaling failed:', error.message);
    return res.status(503).json({ error: 'Could not send WebRTC signaling data.' });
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

app.get('/api/monetization/me', authAttemptLimit, requireFirebaseUser, async (req, res) => {
  try {
    return res.json(await readNovaEntitlements(req.firebaseUser));
  } catch (error) {
    console.error('NOVA entitlements lookup failed:', JSON.stringify({ code: error?.code || null, message: String(error?.message || 'unknown').slice(0, 180) }));
    return res.status(503).json({ error: 'NOVA plan information is temporarily unavailable.' });
  }
});

const allowedModes = new Set(['general', 'learning', 'coding', 'creative']);
const modeInstructions = {
  general: 'Help with general questions.',
  learning: 'Teach concepts step by step and encourage understanding.',
  coding: 'Help explain and troubleshoot code safely.',
  creative: 'Help brainstorm and create original ideas.'
};

app.post('/api/ai/chat', authAttemptLimit, requireFirebaseUser, userAiLimit, requireNovaQuota('ai'), async (req, res) => {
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

app.post('/api/artvision/generate', authAttemptLimit, requireFirebaseUser, artVisionLimit, requireNovaQuota('artvision'), async (req, res) => {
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
