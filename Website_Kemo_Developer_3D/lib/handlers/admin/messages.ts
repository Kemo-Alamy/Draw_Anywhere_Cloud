import { NextRequest } from "next/server";
import { adminDb } from "@/lib/admin";
import { requireAdmin } from "@/lib/admin-auth";
import { json } from "@/lib/server-utils";
export const runtime = "nodejs";

export async function POST(req: NextRequest) {
  if (!(await requireAdmin(req))) return json({ error: "forbidden" }, 403);
  const b = await req.json().catch(() => ({}));
  const c = adminDb().collection("messages");
  if (b.action === "list") {
    const snap = await c.orderBy("createdAt", "desc").limit(100).get();
    return json({ items: snap.docs.map((d) => ({ id: d.id, ...d.data() })) });
  }
  if (typeof b.id === "string" && b.id) {
    if (b.action === "read") { await c.doc(b.id).update({ read: true }); return json({ ok: true }); }
    if (b.action === "delete") { await c.doc(b.id).delete(); return json({ ok: true }); }
  }
  return json({ error: "bad" }, 400);
}
