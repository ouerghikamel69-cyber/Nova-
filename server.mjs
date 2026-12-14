
import express from 'express';
import { GoogleGenAI } from '@google/genai';

const app = express();
app.use(express.json({ limit: '1mb' }));

app.get('/', (_req, res) => {
  res.status(200).send('NOVA Backend is running');
});

app.get('/health', (_req, res) => {
  res.json({ ok: true });
});

app.post('/api/ai/chat', async (req, res) => {
  const { prompt, mode = 'general' } = req.body ?? {};

  if (!prompt || typeof prompt !== 'string') {
    return res.status(400).json({ error: 'Prompt is required.' });
  }

  if (!process.env.GEMINI_API_KEY) {
    return res.status(503).json({ error: 'AI key is not configured.' });
  }

  try {
    const ai = new GoogleGenAI({
      apiKey: process.env.GEMINI_API_KEY
    });

    const response = await ai.models.generateContent({
      model: 'gemini-2.5-flash',
      contents: prompt,
      config: {
        systemInstruction: `You are NOVA AI (${mode} mode). Provide concise, accurate assistance.`
      }
    });

    res.json({ reply: response.text ?? '' });
  } catch (error) {
    console.error('AI request failed:', error);
    res.status(502).json({ error: 'AI service request failed.' });
  }
});

const port = Number(process.env.PORT || 10000);

app.listen(port, '0.0.0.0', () => {
  console.log(`NOVA Backend listening on port ${port}`);
});

