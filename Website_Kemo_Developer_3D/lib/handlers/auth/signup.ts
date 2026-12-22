import { NextRequest } from "next/server";
import { adminAuth, adminDb } from "@/lib/admin";
import { cleanName, clientIp, isEmail, issueOtp, json, MailError, normEmail, rateLimit } from "@/lib/server-utils";

export const runtime = "nodejs";

export async function POST(req: NextRequest) {
  try {
    const body = await req.json().catch(() => ({}));
    const name = cleanName(body.name);
    if (!name) return json({ error: "name" }, 400);
    if (!isEmail(body.email)) return json({ error: "email" }, 400);
    if (typeof body.password !== "string" || body.password.length < 8 || body.password.length > 128)
      return json({ error: "password" }, 400);
    const email = normEmail(body.email);

    if (!(await rateLimit(`signup:ip:${clientIp(req)}`, 8, 3600)) || !(await rateLimit(`signup:e:${email}`, 5, 3600)))
      return json({ error: "busy" }, 429);

    let user;
    try {
      user = await adminAuth().createUser({ email, password: body.password, displayName: name });
    } catch (e: any) {
      if (e?.code === "auth/email-already-exists") return json({ error: "exists" }, 409);
      throw e;
    }
    await adminDb().collection("users").doc(user.uid).set({
      name,
      email,
      verified: false,
      loginCount: 0,
      createdAt: Date.now(),
    });
    await issueOtp(email, "verify");
    return json({ ok: true });
  } catch (e) {
    if (e instanceof MailError) return json({ error: "mail" }, 502);
    console.error("signup", e);
    return json({ error: "server" }, 500);
  }
}
