import { GoogleGenAI } from "@google/genai";

const MODEL = "gemini-3.8-flash";

export default async function handler(req, res) {
  if (req.method !== "POST") {
    res.setHeader("Allow", "POST");
    return res.status(405).json({ error: "Method not allowed" });
  }
  const key = process.env.GEMINI_API_KEY;
  if (!key) return res.status(503).json({ error: "KrixAI backend is not configured. Add GEMINI_API_KEY to Vercel." });
  const message = typeof req.body?.message === "string" ? req.body.message.trim() : "";
  if (!message || message.length > 12000) return res.status(400).json({ error: "Message is empty or too long." });
  try {
    const ai = new GoogleGenAI({ apiKey: key });
    const result = await ai.interactions.create({
      model: MODEL,
      input: message,
      system_instruction: "You are KrixAI, the assistant inside FERIVERBIT on Android. Be concise, practical, and honest. You cannot see or control the phone unless a specific screen or action tool is provided. Never claim to have performed an action you did not perform."
    });
    return res.status(200).json({ text: result.output_text || "I couldn't produce a text response." });
  } catch (error) {
    console.error("KrixAI request failed", error);
    return res.status(502).json({ error: "Gemini request failed. Check the Vercel function logs and Gemini project access." });
  }
}
