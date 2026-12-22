import "server-only";
import { createHash, randomInt, timingSafeEqual } from "crypto";
import emailjs from "@emailjs/nodejs";
import { NextRequest, NextResponse } from "next/server";
import { adminDb } from "./admin";

export const json = (data: unknown, status = 200) =>
  NextResponse.json(data, { status, headers: { "Cache-Control": "no-store" } });

export const clientIp = (req: NextRequest) =>
  (req.headers.get("x-forwarded-for") || "").split(",")[0].trim() || "unknown";

export const isEmail = (s: unknown): s is string =>
  typeof s === "string" && s.length <= 254 && /^[^\s@<>()]+@[^\s@<>()]+\.[^\s@<>()]{2,}$/.test(s);

export const cleanName = (s: unknown): string | null => {
  if (typeof s !== "string") return null;
  const v = s.replace(/[<>]/g, "").replace(/\s+/g, " ").trim();
  return v.length >= 2 && v.length <= 40 ? v : null;
};

export const normEmail = (s: string) => s.trim().toLowerCase();
const docId = (s: string) => createHash("sha256").update(s).digest("hex").slice(0, 40);

/** Firestore-backed rate limiter. Returns true when the call is allowed. */
export async function rateLimit(key: string, max: number, windowSec: number): Promise<boolean> {
  const ref = adminDb().collection("rate").doc(docId(key));
  return adminDb().runTransaction(async (tx) => {
    const snap = await tx.get(ref);
    const now = Date.now();
    const d = snap.data() as { count: number; resetAt: number } | undefined;
    if (!d || d.resetAt < now) {
      tx.set(ref, { count: 1, resetAt: now + windowSec * 1000 });
      return true;
    }
    if (d.count >= max) return false;
    tx.update(ref, { count: d.count + 1 });
    return true;
  });
}

const hashCode = (email: string, purpose: string, code: string) =>
  createHash("sha256").update(`${process.env.OTP_SECRET}|${email}|${purpose}|${code}`).digest("hex");

export type Purpose = "verify" | "reset";

export async function issueOtp(email: string, purpose: Purpose): Promise<void> {
  const code = String(randomInt(0, 1_000_000)).padStart(6, "0");
  const expires = Date.now() + 15 * 60 * 1000;
  await adminDb()
    .collection("otps")
    .doc(docId(`${email}|${purpose}`))
    .set({ hash: hashCode(email, purpose, code), expires, attempts: 0 });

  const time = new Date(expires).toLocaleTimeString("en-GB", {
    hour: "2-digit",
    minute: "2-digit",
    timeZone: "Africa/Cairo",
  });
  try {
    await emailjs.send(
      process.env.EMAILJS_SERVICE_ID!,
      process.env.EMAILJS_TEMPLATE_ID!,
      { email, to_email: email, user_email: email, recipient: email, reply_to: email, code, passcode: code, otp: code, time },
      { publicKey: process.env.EMAILJS_PUBLIC_KEY!, privateKey: process.env.EMAILJS_PRIVATE_KEY! }
    );
  } catch (e) {
    console.error("emailjs send failed:", e);
    throw new MailError();
  }
}

/** The code could not be delivered by EmailJS (settings, quota or template problem). */
export class MailError extends Error {
  constructor() { super("mail"); }
}

/** Verifies and consumes an OTP. Max 5 wrong tries per code. */
export async function checkOtp(email: string, purpose: Purpose, code: unknown): Promise<boolean> {
  if (typeof code !== "string" || !/^\d{6}$/.test(code)) return false;
  const ref = adminDb().collection("otps").doc(docId(`${email}|${purpose}`));
  return adminDb().runTransaction(async (tx) => {
    const snap = await tx.get(ref);
    const d = snap.data() as { hash: string; expires: number; attempts: number } | undefined;
    if (!d || d.expires < Date.now() || d.attempts >= 5) return false;
    const ok = (() => {
      const a = Buffer.from(d.hash);
      const b = Buffer.from(hashCode(email, purpose, code));
      return a.length === b.length && timingSafeEqual(a, b);
    })();
    if (ok) tx.delete(ref);
    else tx.update(ref, { attempts: d.attempts + 1 });
    return ok;
  });
}
