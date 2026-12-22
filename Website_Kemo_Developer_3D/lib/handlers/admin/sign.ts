import { createHash } from "crypto";
import { NextRequest } from "next/server";
import { requireAdmin } from "@/lib/admin-auth";
import { json } from "@/lib/server-utils";
export const runtime = "nodejs";

/** Signed Cloudinary upload: the API secret never leaves the server. */
export async function POST(req: NextRequest) {
  if (!(await requireAdmin(req))) return json({ error: "forbidden" }, 403);
  const apiKey = process.env.CLOUDINARY_API_KEY, apiSecret = process.env.CLOUDINARY_API_SECRET;
  if (!apiKey || !apiSecret) return json({ error: "cloudinary" }, 503);
  const timestamp = Math.floor(Date.now() / 1000);
  const folder = "kemo";
  const signature = createHash("sha1").update(`folder=${folder}&timestamp=${timestamp}${apiSecret}`).digest("hex");
  return json({ cloudName: process.env.NEXT_PUBLIC_CLOUDINARY_CLOUD_NAME || "rxegdc30", apiKey, timestamp, folder, signature });
}
