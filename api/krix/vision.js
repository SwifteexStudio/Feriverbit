export default async function handler(req, res) {
  if (req.method !== "POST") {
    res.setHeader("Allow", "POST");
    return res.status(405).json({ error: "Method not allowed" });
  }
  const key = process.env.GEMINI_API_KEY;
  if (!key) return res.status(503).json({ error: "KrixAI backend is not configured. Add GEMINI_API_KEY to Vercel." });
  const message = typeof req.body?.message === "string" ? req.body.message.trim() : "";
  const image = typeof req.body?.image === "string" ? req.body.image : "";
  if (!message || !image || image.length > 8_000_000) return res.status(400).json({ error: "A message and a valid screen image are required." });
  try {
    const response = await fetch("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:generateContent", {
      method: "POST",
      headers: { "Content-Type": "application/json", "x-goog-api-key": key },
      body: JSON.stringify({
        system_instruction: { parts: [{ text: "You are KrixAI inside FERIVERBIT. You are viewing a user-authorized screenshot of their Android screen. Describe only what is visible, be concise, and never claim to have interacted with the screen." }] },
        contents: [{ role: "user", parts: [
          { text: message },
          { inline_data: { mime_type: "image/jpeg", data: image } }
        ] }]
      })
    });
    const data = await response.json();
    if (!response.ok) {
      console.error("KrixAI vision request failed", data);
      return res.status(502).json({ error: data.error?.message || "Gemini vision request failed." });
    }
    const text = (data.candidates?.[0]?.content?.parts || []).map(part => part.text || "").join("").trim();
    return res.status(200).json({ text: text || "I couldn't interpret that screen." });
  } catch (error) {
    console.error("KrixAI vision error", error);
    return res.status(502).json({ error: "KrixAI vision service is temporarily unavailable." });
  }
}
