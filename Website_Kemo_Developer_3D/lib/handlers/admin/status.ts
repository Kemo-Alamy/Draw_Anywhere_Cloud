import { NextRequest } from "next/server";
import { adminDb } from "@/lib/admin";
import { adminUser } from "@/lib/admin-auth";
import { json } from "@/lib/server-utils";
export const runtime = "nodejs";

export async function POST(req: NextRequest) {
  const u = await adminUser(req);
  if (!u) return json({ admin: false });
  const c = await adminDb().collection("config").doc("admin").get();
  return json({ admin: true, configured: !!c.data()?.hash });
}
