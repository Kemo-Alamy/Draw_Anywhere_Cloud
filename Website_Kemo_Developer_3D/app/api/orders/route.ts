import { NextRequest } from "next/server";
import { randomInt } from "crypto";
import { adminDb } from "@/lib/admin";
import { verifiedUser } from "@/lib/admin-auth";
import { clientIp, json, rateLimit } from "@/lib/server-utils";
export const runtime = "nodejs";

const clean = (v: unknown, n: number) => (typeof v === "string" ? v.replace(/[<>]/g, "").trim().slice(0, n) : "");

/** Customer orders. create: save the order (status "preparing"); list: my orders. Signed-in, verified users only. */
export async function POST(req: NextRequest) {
  const u = await verifiedUser(req);
  if (!u) return json({ error: "auth" }, 401);
  const b = await req.json().catch(() => ({}));
  const db = adminDb();

  if (b.action === "list") {
    const snap = await db.collection("orders").where("uid", "==", u.uid).limit(50).get();
    const items = snap.docs.map((d) => ({ id: d.id, ...d.data() })) as any[];
    items.sort((a, z) => (z.createdAt || 0) - (a.createdAt || 0));
    return json({ items });
  }

  if (b.action === "create") {
    if (!(await rateLimit(`order:${u.uid}`, 10, 3600)) || !(await rateLimit(`orderip:${clientIp(req)}`, 30, 3600))) return json({ error: "rate" }, 429);
    const raw = Array.isArray(b.lines) ? b.lines.slice(0, 30) : [];
    const lines: { id: string; title: string; price: number; qty: number }[] = [];
    for (const l of raw) {
      const id = clean(l?.id, 80), qty = Math.floor(Number(l?.qty));
      if (!id || !(qty >= 1 && qty <= 99)) continue;
      let title = clean(l?.title, 120), price = Number(l?.price);
      if (!id.startsWith("demo-")) {
        // Real products: the price always comes from the database, never from the browser.
        const p = await db.collection("products").doc(id.replace(/\//g, "")).get();
        if (!p.exists) continue;
        title = clean(p.data()?.title, 120) || title;
        price = Number(p.data()?.price);
      }
      if (!title || !Number.isFinite(price) || price < 0 || price > 10_000_000) continue;
      lines.push({ id, title, price, qty });
    }
    if (!lines.length) return json({ error: "empty" }, 400);
    const total = lines.reduce((a, l) => a + l.price * l.qty, 0);
    const num = `KD-${randomInt(100000, 999999)}`;
    const createdAt = Date.now();
    const ref = await db.collection("orders").add({ num, uid: u.uid, email: u.email, name: u.name, lines, total, status: "preparing", createdAt, updatedAt: createdAt });
    return json({ ok: true, id: ref.id, num, total, lines, createdAt, name: u.name, email: u.email });
  }
  return json({ error: "bad" }, 400);
}
