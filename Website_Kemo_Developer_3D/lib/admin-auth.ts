import "server-only";
import { createHash, createHmac, timingSafeEqual } from "crypto";
import { NextRequest } from "next/server";
import { adminAuth, adminDb } from "./admin";

export const ADMIN_EMAIL = (process.env.NEXT_PUBLIC_ADMIN_EMAIL || "kareemammar2025@gmail.com").toLowerCase();
const secret = () => process.env.OTP_SECRET || "";

/** The admin code is stored only as a salted hash (Firestore config/admin). */
export const codeHash = (code: string) => createHash("sha256").update(`${secret()}|admin|${code}`).digest("hex");

export const safeEq = (a: string, b: string) => {
  const x = Buffer.from(a), y = Buffer.from(b);
  return x.length === y.length && timingSafeEqual(x, y);
};

/** Step 1: a signed-in, verified account whose email is the admin email. */
export async function adminUser(req: NextRequest): Promise<{ uid: string; email: string } | null> {
  const token = (req.headers.get("authorization") || "").replace(/^Bearer /, "");
  if (!token) return null;
  try {
    const d = await adminAuth().verifyIdToken(token);
    if (!d.email || d.email.toLowerCase() !== ADMIN_EMAIL) return null;
    const u = await adminDb().collection("users").doc(d.uid).get();
    if (!u.exists || u.data()?.verified !== true) return null;
    return { uid: d.uid, email: d.email };
  } catch {
    return null;
  }
}

const sig = (body: string) => createHmac("sha256", secret()).update(body).digest("hex");
export const signSession = (uid: string, ttlMs = 2 * 60 * 60 * 1000) => {
  const exp = Date.now() + ttlMs;
  const body = `${uid}.${exp}`;
  return { token: `${body}.${sig(body)}`, exp };
};
const verifySession = (token: string | null, uid: string) => {
  if (!token) return false;
  const [u, exp, s] = token.split(".");
  if (u !== uid || !exp || !s || Number(exp) < Date.now()) return false;
  return safeEq(s, sig(`${u}.${exp}`));
};

/** Step 2: the above PLUS a valid session issued after the secret code was entered. */
export async function requireAdmin(req: NextRequest) {
  const u = await adminUser(req);
  if (!u || !verifySession(req.headers.get("x-admin-session"), u.uid)) return null;
  return u;
}

/** Any signed-in, verified visitor (used for likes and comments). */
export async function verifiedUser(req: NextRequest): Promise<{ uid: string; email: string; name: string; admin: boolean } | null> {
  const token = (req.headers.get("authorization") || "").replace(/^Bearer /, "");
  if (!token) return null;
  try {
    const d = await adminAuth().verifyIdToken(token);
    const u = await adminDb().collection("users").doc(d.uid).get();
    if (!u.exists || u.data()?.verified !== true) return null;
    const email = (d.email || "").toLowerCase();
    const raw = String(u.data()?.name || d.name || email.split("@")[0] || "Guest");
    return { uid: d.uid, email, name: raw.replace(/[<>]/g, "").slice(0, 40), admin: email === ADMIN_EMAIL };
  } catch {
    return null;
  }
}
