import { NextRequest } from "next/server";
import { adminDb } from "@/lib/admin";
import { adminUser, codeHash, safeEq, signSession } from "@/lib/admin-auth";
import { clientIp, json, rateLimit } from "@/lib/server-utils";
export const runtime = "nodejs";

export async function POST(req: NextRequest) {
  const u = await adminUser(req);
  if (!u) return json({ error: "forbidden" }, 403);
  if (!(await rateLimit(`admin:${u.uid}`, 6, 900)) || !(await rateLimit(`admin:ip:${clientIp(req)}`, 12, 900))) return json({ error: "rate" }, 429);
  const b = await req.json().catch(() => ({}));
  const code = typeof b.code === "string" ? b.code : "";
  if (code.length < 6 || code.length > 64) return json({ error: "bad" }, 400);

  const ref = adminDb().collection("config").doc("admin");
  const cur = (await ref.get()).data() as { hash?: string } | undefined;
  if (!cur?.hash) {
    // first run: the verified admin account chooses the code
    if (b.setup !== true) return json({ error: "setup" }, 409);
    await ref.set({ hash: codeHash(code), updatedAt: Date.now() });
  } else if (!safeEq(cur.hash, codeHash(code))) {
    return json({ error: "wrong" }, 401);
  }
  const s = signSession(u.uid);
  return json({ session: s.token, exp: s.exp });
}
