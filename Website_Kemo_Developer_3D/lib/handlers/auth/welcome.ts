import { NextRequest } from "next/server";
import { adminAuth, adminDb } from "@/lib/admin";
import { json } from "@/lib/server-utils";

export const runtime = "nodejs";

/** Called right after a successful login: tells the UI whether to greet as new or returning user. */
export async function POST(req: NextRequest) {
  try {
    const token = (req.headers.get("authorization") || "").replace(/^Bearer /, "");
    if (!token) return json({ error: "auth" }, 401);
    const decoded = await adminAuth().verifyIdToken(token);
    const ref = adminDb().collection("users").doc(decoded.uid);
    const snap = await ref.get();
    const d = snap.data() || {};
    if (d.verified !== true) return json({ error: "unverified" }, 403);
    const count = (d.loginCount as number) || 0;
    await ref.set({ loginCount: count + 1, lastLoginAt: Date.now() }, { merge: true });
    return json({ ok: true, name: d.name || decoded.name || "", isNew: count === 0 });
  } catch (e) {
    return json({ error: "auth" }, 401);
  }
}
