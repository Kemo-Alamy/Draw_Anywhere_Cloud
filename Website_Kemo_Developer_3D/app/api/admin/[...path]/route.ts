import { NextRequest, NextResponse } from "next/server";
import { POST as config } from "@/lib/handlers/admin/config";
import { POST as items } from "@/lib/handlers/admin/items";
import { POST as login } from "@/lib/handlers/admin/login";
import { POST as messages } from "@/lib/handlers/admin/messages";
import { POST as orders } from "@/lib/handlers/admin/orders";
import { POST as sign } from "@/lib/handlers/admin/sign";
import { POST as status } from "@/lib/handlers/admin/status";
import { POST as translate } from "@/lib/handlers/admin/translate";
export const runtime = "nodejs";

// One serverless function for the whole /api/admin/* group (Vercel Hobby allows only 12 functions).
const routes: Record<string, (req: NextRequest) => Promise<Response>> = {
  "config": config,
  "items": items,
  "login": login,
  "messages": messages,
  "orders": orders,
  "sign": sign,
  "status": status,
  "translate": translate,
};

export async function POST(req: NextRequest, ctx: { params: Promise<{ path: string[] }> }) {
  const { path } = await ctx.params;
  const h = routes[path.join("/")];
  if (!h) return NextResponse.json({ error: "not found" }, { status: 404 });
  return h(req);
}
