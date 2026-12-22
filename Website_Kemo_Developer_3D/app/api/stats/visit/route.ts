import { NextRequest } from "next/server";
import { FieldValue } from "firebase-admin/firestore";
import { adminDb } from "@/lib/admin";
import { clientIp, json, rateLimit } from "@/lib/server-utils";
export const runtime = "nodejs";

export async function POST(req: NextRequest) {
  try {
    if (!(await rateLimit(`visit:${clientIp(req)}`, 20, 3600))) return json({ ok: true });
    await adminDb().collection("config").doc("stats").set({ visits: FieldValue.increment(1) }, { merge: true });
    return json({ ok: true });
  } catch {
    return json({ ok: false });
  }
}
