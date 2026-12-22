import { NextRequest } from "next/server";
import { adminAuth, adminDb } from "@/lib/admin";
import { checkOtp, clientIp, isEmail, json, normEmail, rateLimit } from "@/lib/server-utils";

export const runtime = "nodejs";

export async function POST(req: NextRequest) {
  try {
    const body = await req.json().catch(() => ({}));
    if (!isEmail(body.email)) return json({ error: "email" }, 400);
    if (typeof body.password !== "string" || body.password.length < 8 || body.password.length > 128)
      return json({ error: "password" }, 400);
    const email = normEmail(body.email);
    if (!(await rateLimit(`reset:ip:${clientIp(req)}`, 20, 900))) return json({ error: "busy" }, 429);

    if (!(await checkOtp(email, "reset", body.code))) return json({ error: "code" }, 400);
    const user = await adminAuth().getUserByEmail(email);
    await adminAuth().updateUser(user.uid, { password: body.password });
    await adminAuth().revokeRefreshTokens(user.uid);
    await adminDb().collection("users").doc(user.uid).set({ verified: true }, { merge: true });
    return json({ ok: true });
  } catch (e) {
    console.error("forgot/reset", e);
    return json({ error: "server" }, 500);
  }
}
