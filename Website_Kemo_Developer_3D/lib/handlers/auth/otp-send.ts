import { NextRequest } from "next/server";
import { adminAuth, adminDb } from "@/lib/admin";
import { clientIp, isEmail, issueOtp, json, MailError, normEmail, rateLimit } from "@/lib/server-utils";

export const runtime = "nodejs";

/** (Re)sends the first-login verification code. Always answers ok to avoid leaking which emails exist. */
export async function POST(req: NextRequest) {
  try {
    const body = await req.json().catch(() => ({}));
    if (!isEmail(body.email)) return json({ error: "email" }, 400);
    const email = normEmail(body.email);
    if (!(await rateLimit(`otp:ip:${clientIp(req)}`, 10, 3600)) || !(await rateLimit(`otp:e:${email}`, 3, 600)))
      return json({ error: "busy" }, 429);

    const user = await adminAuth().getUserByEmail(email).catch(() => null);
    if (user) {
      const doc = await adminDb().collection("users").doc(user.uid).get();
      if (!doc.exists || doc.data()?.verified !== true) await issueOtp(email, "verify");
    }
    return json({ ok: true });
  } catch (e) {
    if (e instanceof MailError) return json({ error: "mail" }, 502);
    console.error("otp/send", e);
    return json({ error: "server" }, 500);
  }
}
