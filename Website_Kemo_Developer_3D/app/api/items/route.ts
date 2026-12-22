import { NextRequest, NextResponse } from "next/server";
import { adminDb } from "@/lib/admin";

export const runtime = "nodejs";

const FIELDS = ["title", "titleEn", "sub", "subEn", "tag", "tagEn", "body", "bodyEn", "image", "url", "price", "year", "versions"] as const;

/** Public read of projects / products. Goes through the Admin SDK so Firestore rules can stay "deny all". */
export async function GET(req: NextRequest) {
  const kind = req.nextUrl.searchParams.get("kind") === "product" ? "products" : "projects";
  try {
    const snap = await adminDb().collection(kind).orderBy("createdAt", "desc").limit(40).get();
    const items = snap.docs.map((d) => {
      const x = d.data() as Record<string, unknown>;
      const o: Record<string, unknown> = { id: d.id };
      for (const f of FIELDS) if (x[f] !== undefined) o[f] = x[f];
      return o;
    });
    return NextResponse.json({ items }, { headers: { "Cache-Control": "public, max-age=0, s-maxage=3" } });
  } catch {
    return NextResponse.json({ items: [] }, { headers: { "Cache-Control": "no-store" } });
  }
}
