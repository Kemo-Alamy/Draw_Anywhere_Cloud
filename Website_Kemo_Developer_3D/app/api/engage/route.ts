import { NextRequest } from "next/server";
import { FieldValue } from "firebase-admin/firestore";
import { adminDb } from "@/lib/admin";
import { verifiedUser } from "@/lib/admin-auth";
import { json, rateLimit } from "@/lib/server-utils";
export const runtime = "nodejs";

const okId = (s: unknown): s is string => typeof s === "string" && /^[A-Za-z0-9_-]{4,40}$/.test(s);

/** Likes + comments of one project. Reads are public; writes need a verified account. */
export async function GET(req: NextRequest) {
  const id = req.nextUrl.searchParams.get("id");
  if (!okId(id)) return json({ likes: 0, liked: false, comments: [] });
  const ref = adminDb().collection("projects").doc(id);
  const [p, cs, me] = await Promise.all([
    ref.get(),
    ref.collection("comments").orderBy("createdAt", "desc").limit(100).get(),
    verifiedUser(req),
  ]);
  if (!p.exists) return json({ likes: 0, liked: false, comments: [] });
  const liked = me ? (await ref.collection("likes").doc(me.uid).get()).exists : false;
  return json({
    likes: p.data()?.likes || 0,
    liked,
    me: me ? { uid: me.uid, admin: me.admin } : null,
    comments: cs.docs.map((d) => ({ id: d.id, name: d.data().name, text: d.data().text, uid: d.data().uid, createdAt: d.data().createdAt })),
  });
}

export async function POST(req: NextRequest) {
  const me = await verifiedUser(req);
  if (!me) return json({ error: "auth" }, 401);
  const b = await req.json().catch(() => ({}));
  if (!okId(b.id)) return json({ error: "bad" }, 400);
  const ref = adminDb().collection("projects").doc(b.id);
  if (!(await ref.get()).exists) return json({ error: "none" }, 404);

  if (b.action === "like") {
    if (!(await rateLimit(`like:${me.uid}`, 30, 600))) return json({ error: "rate" }, 429);
    const lref = ref.collection("likes").doc(me.uid);
    const liked = await adminDb().runTransaction(async (tx) => {
      const s = await tx.get(lref);
      if (s.exists) { tx.delete(lref); tx.update(ref, { likes: FieldValue.increment(-1) }); return false; }
      tx.set(lref, { at: Date.now() });
      tx.update(ref, { likes: FieldValue.increment(1) });
      return true;
    });
    const likes = (await ref.get()).data()?.likes || 0;
    return json({ liked, likes: Math.max(0, likes) });
  }
  if (b.action === "comment") {
    const text = typeof b.text === "string" ? b.text.replace(/[<>]/g, "").trim() : "";
    if (text.length < 2 || text.length > 400) return json({ error: "bad" }, 400);
    if (!(await rateLimit(`pc:${me.uid}`, 5, 600))) return json({ error: "rate" }, 429);
    await ref.collection("comments").add({ uid: me.uid, name: me.name, text, createdAt: Date.now() });
    await ref.update({ commentCount: FieldValue.increment(1) });
    return json({ ok: true });
  }
  if (b.action === "delete" && okId(b.cid)) {
    const cref = ref.collection("comments").doc(b.cid);
    const c = await cref.get();
    if (!c.exists || (c.data()?.uid !== me.uid && !me.admin)) return json({ error: "forbidden" }, 403);
    await cref.delete();
    await ref.update({ commentCount: FieldValue.increment(-1) });
    return json({ ok: true });
  }
  return json({ error: "bad" }, 400);
}
