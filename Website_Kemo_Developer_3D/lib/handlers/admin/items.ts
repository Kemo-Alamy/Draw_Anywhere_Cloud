import { NextRequest } from "next/server";
import { adminDb } from "@/lib/admin";
import { requireAdmin } from "@/lib/admin-auth";
import { createHash } from "crypto";
import { json } from "@/lib/server-utils";
export const runtime = "nodejs";

const CLOUD = process.env.NEXT_PUBLIC_CLOUDINARY_CLOUD_NAME || "rxegdc30";
const str = (v: unknown, max: number) => (typeof v === "string" ? v.replace(/[<>]/g, "").trim().slice(0, max) : "");
const httpUrl = (v: unknown) => { const s = str(v, 300); return /^https?:\/\/[^\s]+$/i.test(s) ? s : ""; };

/** Public id of one of OUR uploads (folder "kemo/") from its delivery URL, else null. */
const publicId = (url: unknown) => {
  if (typeof url !== "string") return null;
  const m = url.match(new RegExp(`^https://res\\.cloudinary\\.com/${CLOUD}/image/upload/(?:[^/]+/)*?(?:v\\d+/)?(kemo/[^?#]+?)(?:\\.[a-z0-9]+)?(?:[?#].*)?$`, "i"));
  return m ? decodeURIComponent(m[1]) : null;
};

/** Best-effort: delete the old image from Cloudinary unless another project/product still uses it. Never throws. */
async function dropImage(url: unknown, keepIn?: { col: string; id: string }) {
  try {
    const pid = publicId(url);
    const key = process.env.CLOUDINARY_API_KEY, secret = process.env.CLOUDINARY_API_SECRET;
    if (!pid || !key || !secret) return;
    for (const col of ["projects", "products"]) {
      const snap = await adminDb().collection(col).where("image", "==", url).limit(3).get();
      if (snap.docs.some((d) => !(keepIn && keepIn.col === col && keepIn.id === d.id))) return;
    }
    const timestamp = Math.floor(Date.now() / 1000);
    const signature = createHash("sha1").update(`invalidate=true&public_id=${pid}&timestamp=${timestamp}${secret}`).digest("hex");
    const body = new URLSearchParams({ public_id: pid, timestamp: String(timestamp), api_key: key, signature, invalidate: "true" });
    await fetch(`https://api.cloudinary.com/v1_1/${CLOUD}/image/destroy`, { method: "POST", body });
  } catch { /* the item change already succeeded; a leftover image is harmless */ }
}

export async function POST(req: NextRequest) {
  if (!(await requireAdmin(req))) return json({ error: "forbidden" }, 403);
  const b = await req.json().catch(() => ({}));
  const col = b.kind === "product" ? "products" : "projects";
  const c = adminDb().collection(col);

  if (b.action === "delete" && typeof b.id === "string") {
    const old = (await c.doc(b.id).get()).data()?.image;
    await c.doc(b.id).delete();
    await dropImage(old, { col, id: b.id });
    return json({ ok: true });
  }
  if (b.action === "list") {
    const snap = await c.orderBy("createdAt", "desc").limit(100).get();
    return json({ items: snap.docs.map((d) => ({ id: d.id, ...d.data() })) });
  }
  if (b.action === "save") {
    const x = b.data || {};
    const title = str(x.title, 80);
    if (!title) return json({ error: "title" }, 400);
    const img = str(x.image, 400);
    const price = Number(x.price);
    const doc: Record<string, unknown> = {
      title, titleEn: str(x.titleEn, 80), sub: str(x.sub, 100), subEn: str(x.subEn, 100),
      tag: str(x.tag, 30), tagEn: str(x.tagEn, 30), body: str(x.body, 1200), bodyEn: str(x.bodyEn, 1200),
      year: str(x.year, 10), url: httpUrl(x.url),
      image: img.startsWith(`https://res.cloudinary.com/${CLOUD}/`) ? img : "",
      updatedAt: Date.now(),
    };
    if (col === "projects") {
      // app versions: [{v, url, note}], oldest first; the last one is the latest release
      const vs = Array.isArray(x.versions) ? x.versions.slice(0, 30) : [];
      doc.versions = vs.map((q: any) => ({
        v: str(q?.v, 20), url: httpUrl(q?.url), note: str(q?.note, 80),
        // every version keeps its own name and details, so older ones can still be viewed as they were
        title: str(q?.title, 80), titleEn: str(q?.titleEn, 80), sub: str(q?.sub, 100), subEn: str(q?.subEn, 100),
        body: str(q?.body, 1200), bodyEn: str(q?.bodyEn, 1200),
      })).filter((q: { url: string }) => q.url);
    }
    if (col === "products" && Number.isFinite(price) && price >= 0 && price < 10_000_000) doc.price = price;
    if (typeof b.id === "string" && b.id) {
      const old = (await c.doc(b.id).get()).data()?.image;
      await c.doc(b.id).set(doc, { merge: true });
      if (old && old !== doc.image) await dropImage(old, { col, id: b.id });
      return json({ ok: true, id: b.id });
    }
    const ref = await c.add({ ...doc, createdAt: Date.now() });
    return json({ ok: true, id: ref.id });
  }
  return json({ error: "bad" }, 400);
}
