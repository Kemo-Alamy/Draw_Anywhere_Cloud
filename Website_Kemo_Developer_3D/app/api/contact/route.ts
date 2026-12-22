import { NextRequest } from "next/server";
import { adminAuth, adminDb } from "@/lib/admin";
import { cleanName, clientIp, isEmail, json, normEmail, rateLimit } from "@/lib/server-utils";

export const runtime = "nodejs";

/** Contact form → Firestore `messages` (read later from the admin dashboard). No client writes are ever allowed. */
export async function POST(req: NextRequest) {
  try {
    const b = await req.json().catch(() => ({}));
    if (typeof b.hp === "string" && b.hp.length > 0) return json({ ok: true }); // honeypot: silently drop bots

    const name = cleanName(b.name);
    const message = typeof b.message === "string" ? b.message.trim() : "";
    if (!name || !isEmail(b.email) || message.length < 10 || message.length > 1500) return json({ error: "bad" }, 400);
    const email = normEmail(b.email);

    if (!(await rateLimit(`contact:ip:${clientIp(req)}`, 5, 3600))) return json({ error: "rate" }, 429);
    if (!(await rateLimit(`contact:em:${email}`, 5, 3600))) return json({ error: "rate" }, 429);

    // attach the account id when the visitor is signed in (optional)
    let uid: string | null = null;
    const token = (req.headers.get("authorization") || "").replace(/^Bearer /, "");
    if (token) uid = await adminAuth().verifyIdToken(token).then((d) => d.uid).catch(() => null);

    await adminDb().collection("messages").add({ name, email, message, uid, read: false, createdAt: Date.now() });
    return json({ ok: true });
  } catch (e) {
    console.error("contact failed:", e instanceof Error ? e.message : e);
    return json({ error: "server" }, 500);
  }
}
