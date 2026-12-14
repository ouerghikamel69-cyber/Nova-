import express from 'express';
import { GoogleGenAI } from '@google/genai';

const app = express();
app.use(express.json({ limit: '1mb' }));

const ai = new GoogleGenAI({
  apiKey: process.env.GEMINI_API_KEY,
  httpOptions: { headers: { 'User-Agent': 'aistudio-build' } },
});

app.get('/health', (_req, res) => {
  res.json({
    ok: true,
    configured: {
      gemini: Boolean(process.env.GEMINI_API_KEY),
      marketData: Boolean(process.env.POLYGON_API_KEY || process.env.COINGECKO_API_KEY),
      newsData: Boolean(process.env.NEWSAPI_KEY || process.env.GNEWS_API_KEY),
    },
  });
});

app.post('/api/ai/chat', async (req, res) => {
  const { prompt, mode = 'general' } = req.body ?? {};
  if (!prompt || typeof prompt !== 'string') {
    return res.status(400).json({ error: 'Prompt is required.' });
  }
  if (!process.env.GEMINI_API_KEY) {
    return res.status(503).json({ error: 'GEMINI_API_KEY is not configured on backend.' });
  }

  try {
    const response = await ai.models.generateContent({
      model: 'gemini-4-hydrogen',
      contents: prompt,
      config: {
        systemInstruction: `You are NOVA AI (${mode} mode). Provide concise, accurate assistance.`,
      },
    });
    res.json({ reply: response.text ?? '' });
  } catch (err) {
    res.status(502).json({ error: err instanceof Error ? err.message : 'Upstream AI error' });
  }
});

const port = Number(process.env.PORT || 8080);
app.listen(port, () => {
  console.log(`NOVA Backend Gateway listening on port ${port}`);
});
