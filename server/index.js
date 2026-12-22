import "dotenv/config";
import express from "express";

const app = express();
app.use(express.json({ limit: "20kb" }));

app.get("/health", (_req, res) => res.json({ ok: true, service: "POVIA" }));

app.post("/chat", async (req, res) => {
  const message = typeof req.body?.message === "string" ? req.body.message.trim() : "";
  if (!message) return res.status(400).json({ error: "message is required" });
  if (message.length > 4000) return res.status(413).json({ error: "message too long" });

  const apiKey = process.env.OPENAI_API_KEY;
  if (!apiKey) return res.status(503).json({ error: "Server API key is not configured" });

  try {
    const upstream = await fetch("https://api.openai.com/v1/responses", {
      method: "POST",
      headers: {
        "Authorization": `Bearer ${apiKey}`,
        "Content-Type": "application/json"
      },
      body: JSON.stringify({
        model: "gpt-4.1-mini",
        instructions: "You are POVIA, a helpful Persian-speaking personal voice assistant. Reply naturally and concisely in Persian.",
        input: message,
        max_output_tokens: 500
      })
    });

    const data = await upstream.json();
    if (!upstream.ok) {
      console.error("OpenAI API error:", upstream.status, data?.error?.message);
      return res.status(502).json({ error: "AI provider request failed" });
    }

    const reply = (data.output ?? [])
      .flatMap(item => item.content ?? [])
      .filter(part => part.type === "output_text")
      .map(part => part.text)
      .join("\n")
      .trim();

    return res.json({ reply: reply || "پاسخی دریافت نشد." });
  } catch (error) {
    console.error("Request failed:", error.message);
    return res.status(500).json({ error: "Internal server error" });
  }
});

const port = Number(process.env.PORT || 3000);
app.listen(port, () => console.log(`POVIA server listening on ${port}`));
