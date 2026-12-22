import { NextRequest, NextResponse } from "next/server";
import { adminDb } from "@/lib/admin";
import { verifiedUser } from "@/lib/admin-auth";
import { json, rateLimit } from "@/lib/server-utils";
export const runtime = "nodejs";

/** Visitor wall: anyone reads, verified accounts write. */
export async function GET(req: NextRequest) {
  try {
    const [snap, me] = await Promise.all([
      adminDb().collection("visitorComments").orderBy("createdAt", "desc").limit(100).get(),
      verifiedUser(req),
    ]);
    return json({
      me: me ? { uid: me.uid, admin: me.admin, name: me.name } : null,
      items: snap.docs.map((d) => ({ id: d.id, name: d.data().name, text: d.data().text, uid: d.data().uid, createdAt: d.data().createdAt })),
    });
  } catch {
    return NextResponse.json({ items: [], me: null });
  }
}

export async function POST(req: NextRequest) {
  const me = await verifiedUser(req);
  if (!me) return json({ error: "auth" }, 401);
  const b = await req.json().catch(() => ({}));
  const c = adminDb().collection("visitorComments");
  if (b.action === "delete" && typeof b.id === "string" && /^[A-Za-z0-9]{10,40}$/.test(b.id)) {
    const d = await c.doc(b.id).get();
    if (!d.exists || (d.data()?.uid !== me.uid && !me.admin)) return json({ error: "forbidden" }, 403);
    await c.doc(b.id).delete();
    return json({ ok: true });
  }
  const text = typeof b.text === "string" ? b.text.replace(/[<>]/g, "").trim() : "";
  if (text.length < 2 || text.length > 500) return json({ error: "bad" }, 400);
  if (!(await rateLimit(`vc:${me.uid}`, 3, 600))) return json({ error: "rate" }, 429);
  await c.add({ uid: me.uid, name: me.name, text, createdAt: Date.now() });
  return json({ ok: true });
}
