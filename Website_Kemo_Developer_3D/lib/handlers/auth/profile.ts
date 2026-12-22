import { NextRequest } from "next/server";
import { adminAuth, adminDb } from "@/lib/admin";
import { cleanName, json, rateLimit } from "@/lib/server-utils";

export const runtime = "nodejs";

/** Lets a signed-in, verified user change their display name. */
export async function POST(req: NextRequest) {
  try {
    const token = (req.headers.get("authorization") || "").replace(/^Bearer /, "");
    if (!token) return json({ error: "auth" }, 401);
    const decoded = await adminAuth().verifyIdToken(token);
    const ref = adminDb().collection("users").doc(decoded.uid);
    if ((await ref.get()).data()?.verified !== true) return json({ error: "unverified" }, 403);
    if (!(await rateLimit(`profile:${decoded.uid}`, 10, 3600))) return json({ error: "busy" }, 429);
    const body = await req.json().catch(() => ({}));
    const name = cleanName(body.name);
    if (!name) return json({ error: "name" }, 400);
    await adminAuth().updateUser(decoded.uid, { displayName: name });
    await ref.set({ name }, { merge: true });
    return json({ ok: true, name });
  } catch (e) {
    console.error("profile", e);
    return json({ error: "server" }, 500);
  }
}
