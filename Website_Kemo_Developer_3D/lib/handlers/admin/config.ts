import { NextRequest } from "next/server";
import { adminDb } from "@/lib/admin";
import { requireAdmin } from "@/lib/admin-auth";
import { json } from "@/lib/server-utils";
export const runtime = "nodejs";

const IDS = ["whatsapp", "mail", "github", "facebook", "instagram", "tiktok", "youtube", "linkedin", "telegram", "x"];

export async function POST(req: NextRequest) {
  if (!(await requireAdmin(req))) return json({ error: "forbidden" }, 403);
  const b = await req.json().catch(() => ({}));
  const ref = adminDb().collection("config").doc("site");
  const st = adminDb().collection("config").doc("stats");
  if (b.action === "getStats") { const d = (await st.get()).data() || {}; return json({ sales: d.sales || 0, clients: d.clients || 0, visits: d.visits || 0 }); }
  if (b.action === "saveStats") {
    const n = (v: unknown) => { const x = Math.floor(Number(v)); return Number.isFinite(x) && x >= 0 && x < 1e9 ? x : 0; };
    await st.set({ sales: n(b.sales), clients: n(b.clients) }, { merge: true });
    return json({ ok: true });
  }
  if (b.action === "getAbout") return json({ about: (await ref.get()).data()?.about || {} });
  if (b.action === "saveAbout" && b.about && typeof b.about === "object") {
    const t = (v: unknown, n: number) => (typeof v === "string" ? v.replace(/[<>]/g, "").trim().slice(0, n) : "");
    const out: Record<string, unknown[]> = {};
    for (const lang of ["ar", "en"]) {
      const arr = Array.isArray(b.about[lang]) ? b.about[lang].slice(0, 3) : [];
      out[lang] = arr.map((x: any) => ({ l1: t(x?.l1, 60), l2: t(x?.l2, 60), p: t(x?.p, 700) }));
    }
    await ref.set({ about: out, updatedAt: Date.now() }, { merge: true });
    return json({ ok: true });
  }
  if (b.action === "get") return json({ socials: (await ref.get()).data()?.socials || {} });
  if (b.action === "save" && b.socials && typeof b.socials === "object") {
    const out: Record<string, string> = {};
    for (const id of IDS) {
      const v = typeof b.socials[id] === "string" ? b.socials[id].trim().slice(0, 300) : "";
      if (v && /^(https?:\/\/|mailto:)/i.test(v)) out[id] = v;
    }
    await ref.set({ socials: out, updatedAt: Date.now() }, { merge: true });
    return json({ ok: true });
  }
  return json({ error: "bad" }, 400);
}
