import { NextRequest, NextResponse } from "next/server";
import { POST as forgot_request } from "@/lib/handlers/auth/forgot-request";
import { POST as forgot_reset } from "@/lib/handlers/auth/forgot-reset";
import { POST as otp_send } from "@/lib/handlers/auth/otp-send";
import { POST as otp_verify } from "@/lib/handlers/auth/otp-verify";
import { POST as signup } from "@/lib/handlers/auth/signup";
import { POST as profile } from "@/lib/handlers/auth/profile";
import { POST as welcome } from "@/lib/handlers/auth/welcome";
export const runtime = "nodejs";

// One serverless function for the whole /api/auth/* group (Vercel Hobby allows only 12 functions).
const routes: Record<string, (req: NextRequest) => Promise<Response>> = {
  "forgot/request": forgot_request,
  "forgot/reset": forgot_reset,
  "otp/send": otp_send,
  "otp/verify": otp_verify,
  "signup": signup,
  "welcome": welcome,
  "profile": profile,
};

export async function POST(req: NextRequest, ctx: { params: Promise<{ path: string[] }> }) {
  const { path } = await ctx.params;
  const h = routes[path.join("/")];
  if (!h) return NextResponse.json({ error: "not found" }, { status: 404 });
  return h(req);
}
