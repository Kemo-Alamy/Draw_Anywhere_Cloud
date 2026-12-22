import { NextRequest } from "next/server";
import { adminDb } from "@/lib/admin";
import { requireAdmin } from "@/lib/admin-auth";
import { json } from "@/lib/server-utils";
export const runtime = "nodejs";

const STATUS = ["preparing", "delivering", "delivered"];

export async function POST(req: NextRequest) {
  if (!(await requireAdmin(req))) return json({ error: "forbidden" }, 403);
  const b = await req.json().catch(() => ({}));
  const c = adminDb().collection("orders");
  if (b.action === "summary") {
    const [snap, cfg] = await Promise.all([c.orderBy("createdAt", "desc").limit(1000).get(), adminDb().collection("config").doc("stats").get()]);
    const o = snap.docs.map((d) => d.data() as any);
    const by = { preparing: 0, delivering: 0, delivered: 0 } as Record<string, number>;
    let revenue = 0, pending = 0;
    const cust = new Set<string>(), prod: Record<string, { title: string; qty: number; sum: number }> = {};
    const day = 86400000, now = new Date(); now.setHours(0, 0, 0, 0);
    const days = Array.from({ length: 7 }, (_, i) => ({ t: now.getTime() - (6 - i) * day, orders: 0, revenue: 0 }));
    for (const x of o) {
      by[x.status] = (by[x.status] || 0) + 1;
      cust.add(x.uid);
      if (x.status === "delivered") revenue += x.total || 0; else pending += x.total || 0;
      for (const l of x.lines || []) { const k = prod[l.id] || (prod[l.id] = { title: l.title, qty: 0, sum: 0 }); k.qty += l.qty; k.sum += l.qty * l.price; }
      const d = days.find((z) => x.createdAt >= z.t && x.createdAt < z.t + day);
      if (d) { d.orders++; d.revenue += x.total || 0; }
    }
    return json({
      orders: o.length, by, revenue, pending, customers: cust.size, visits: cfg.data()?.visits || 0,
      avg: o.length ? Math.round((revenue + pending) / o.length) : 0,
      top: Object.values(prod).sort((a, z) => z.qty - a.qty).slice(0, 5), days,
    });
  }
  if (b.action === "list") {
    const snap = await c.orderBy("createdAt", "desc").limit(300).get();
    return json({ items: snap.docs.map((d) => ({ id: d.id, ...d.data() })) });
  }
  if (typeof b.id === "string" && b.id) {
    if (b.action === "status" && STATUS.includes(b.status)) { await c.doc(b.id).update({ status: b.status, updatedAt: Date.now() }); return json({ ok: true }); }
    if (b.action === "delete") { await c.doc(b.id).delete(); return json({ ok: true }); }
  }
  return json({ error: "bad" }, 400);
}
