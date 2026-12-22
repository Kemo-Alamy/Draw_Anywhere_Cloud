import { NextResponse } from "next/server";
import { adminDb } from "@/lib/admin";
export const runtime = "nodejs";

/** Public site settings (social links edited from the dashboard). */
export async function GET() {
  try {
    const d = await adminDb().collection("config").doc("site").get();
    return NextResponse.json({ socials: d.data()?.socials || {}, about: d.data()?.about || {} }, { headers: { "Cache-Control": "public, s-maxage=60, stale-while-revalidate=300" } });
  } catch {
    return NextResponse.json({ socials: {} }, { headers: { "Cache-Control": "no-store" } });
  }
}
