import { NextRequest } from "next/server";
import { adminAuth, adminDb } from "@/lib/admin";
import { cleanName, clientIp, isEmail, issueOtp, json, normEmail, rateLimit } from "@/lib/server-utils";

export const runtime = "nodejs";

export async function POST(req: NextRequest) {
  try {
    const body = await req.json().catch(() => ({}));
    const name = cleanName(body.name);
    if (!name) return json({ error: "name" }, 400);
    if (!isEmail(body.email)) return json({ error: "email" }, 400);
    const email = normEmail(body.email);
    if (!(await rateLimit(`forgot:ip:${clientIp(req)}`, 10, 3600)) || !(await rateLimit(`forgot:e:${email}`, 4, 3600)))
      return json({ error: "busy" }, 429);

    const user = await adminAuth().getUserByEmail(email).catch(() => null);
    const doc = user ? await adminDb().collection("users").doc(user.uid).get() : null;
    const stored = (doc?.data()?.name as string | undefined) || user?.displayName || "";
    if (!user || stored.trim().toLowerCase() !== name.toLowerCase()) return json({ error: "mismatch" }, 400);

    await issueOtp(email, "reset");
    return json({ ok: true });
  } catch (e) {
    console.error("forgot/request", e);
    return json({ error: "server" }, 500);
  }
}
