import { NextRequest } from "next/server";
import { requireAdmin } from "@/lib/admin-auth";
import { json } from "@/lib/server-utils";
export const runtime = "nodejs";

async function google(text: string, from: string, to: string) {
  const u = `https://translate.googleapis.com/translate_a/single?client=gtx&sl=${from}&tl=${to}&dt=t&q=${encodeURIComponent(text)}`;
  const r = await fetch(u, { signal: AbortSignal.timeout(8000) });
  if (!r.ok) throw new Error("g" + r.status);
  const d = await r.json();
  return (d[0] as [string][]).map((x) => x[0]).join("");
}
async function myMemory(text: string, from: string, to: string) {
  const u = `https://api.mymemory.translated.net/get?q=${encodeURIComponent(text.slice(0, 450))}&langpair=${from}|${to}`;
  const r = await fetch(u, { signal: AbortSignal.timeout(8000) });
  if (!r.ok) throw new Error("m" + r.status);
  const d = await r.json();
  const t = d?.responseData?.translatedText;
  if (!t) throw new Error("empty");
  return String(t);
}

/** Admin-only, no API key / no card: unofficial Google endpoint, MyMemory as fallback. */
export async function POST(req: NextRequest) {
  if (!(await requireAdmin(req))) return json({ error: "forbidden" }, 403);
  const b = await req.json().catch(() => ({}));
  const text = String(b.text || "").trim().slice(0, 3000);
  const from = b.from === "en" ? "en" : "ar", to = from === "ar" ? "en" : "ar";
  if (!text) return json({ text: "" });
  try { return json({ text: await google(text, from, to) }); } catch {}
  try { return json({ text: await myMemory(text, from, to) }); } catch {}
  return json({ error: "translate" }, 502);
}
