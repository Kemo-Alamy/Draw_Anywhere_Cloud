import { NextResponse } from "next/server";
import { adminDb } from "@/lib/admin";
export const runtime = "nodejs";

export async function GET() {
  try {
    const db = adminDb();
    const [cfg, projects, products, vc, ords] = await Promise.all([
      db.collection("config").doc("stats").get(),
      db.collection("projects").limit(200).get(),
      db.collection("products").count().get(),
      db.collection("visitorComments").count().get(),
      db.collection("orders").limit(1000).get(),
    ]);
    let likes = 0, comments = vc.data().count;
    const top = projects.docs
      .map((d) => { const x = d.data(); likes += x.likes || 0; comments += x.commentCount || 0; return { title: x.title as string, likes: (x.likes || 0) as number }; })
      .sort((a, b) => b.likes - a.likes)
      .slice(0, 5)
      .filter((t) => t.likes > 0);
    const c = cfg.data() || {};
    const od = ords.docs.map((d) => d.data());
    const sales = od.filter((x) => x.status === "delivered").length;
    const clients = new Set(od.map((x) => x.uid)).size;
    return NextResponse.json(
      { visits: c.visits || 0, sales, clients, projects: projects.size, products: products.data().count, likes, comments, top },
      { headers: { "Cache-Control": "public, s-maxage=60, stale-while-revalidate=300" } }
    );
  } catch {
    return NextResponse.json({ visits: 0, sales: 0, clients: 0, projects: 0, products: 0, likes: 0, comments: 0, top: [] }, { headers: { "Cache-Control": "no-store" } });
  }
}
