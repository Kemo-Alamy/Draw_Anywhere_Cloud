import { NextRequest } from "next/server";
import { adminAuth, adminDb } from "@/lib/admin";
import { checkOtp, clientIp, isEmail, json, normEmail, rateLimit } from "@/lib/server-utils";

export const runtime = "nodejs";

export async function POST(req: NextRequest) {
  try {
    const body = await req.json().catch(() => ({}));
    if (!isEmail(body.email)) return json({ error: "email" }, 400);
    const email = normEmail(body.email);
    if (!(await rateLimit(`verify:ip:${clientIp(req)}`, 20, 900))) return json({ error: "busy" }, 429);

    if (!(await checkOtp(email, "verify", body.code))) return json({ error: "code" }, 400);
    const user = await adminAuth().getUserByEmail(email);
    await adminDb().collection("users").doc(user.uid).set({ verified: true }, { merge: true });
    return json({ ok: true });
  } catch (e) {
    console.error("otp/verify", e);
    return json({ error: "server" }, 500);
  }
}
