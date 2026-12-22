"use client";
import { useEffect, useState } from "react";
import Link from "next/link";
import Footer from "@/components/Footer";
import { useAuth } from "@/lib/auth";
import { useI18n } from "@/lib/i18n";
import { post } from "@/lib/api";
import { Icon, IconName } from "@/lib/icons";

type O = { id: string; num: string; status: "preparing" | "delivering" | "delivered"; total: number; createdAt: number; lines: { title: string; qty: number; price: number }[] };
const STEPS: { k: O["status"]; ic: IconName; ar: string; en: string }[] = [
  { k: "preparing", ic: "box", ar: "جاري التجهيز", en: "Preparing" },
  { k: "delivering", ic: "ship", ar: "جاري التسليم", en: "Delivering" },
  { k: "delivered", ic: "done", ar: "تم التسليم", en: "Delivered" },
];

export default function OrdersPage() {
  const { user, ready } = useAuth();
  const { lang } = useI18n();
  const ar = lang === "ar";
  const [items, setItems] = useState<O[] | null>(null);
  const [fail, setFail] = useState(false);
  const load = async () => {
    if (!user) return;
    const token = await user.getIdToken().catch(() => "");
    const r = await post<{ items: O[] }>("/api/orders", { action: "list" }, token);
    if (r.ok) setItems(r.data.items || []); else setFail(true);
  };
  useEffect(() => { if (user) { load(); const t = setInterval(load, 30000); return () => clearInterval(t); } }, [user]); // eslint-disable-line react-hooks/exhaustive-deps
  const cur = ar ? "ج.م" : "EGP";
  return (
    <>
      <main className="pg dark">
        <p className="pg-lead">{ar ? "تتبّع طلبي" : "Track my order"}</p>
        {!ready ? null : !user ? (
          <div className="ord-empty"><Icon n="receipt" size={40} /><p>{ar ? "سجّل دخولك علشان تشوف طلباتك" : "Sign in to see your orders"}</p><Link className="dbtn solid" href="/signin">{ar ? "تسجيل الدخول" : "Sign in"}</Link></div>
        ) : fail ? (
          <div className="ord-empty"><p>{ar ? "مقدرتش أحمّل الطلبات." : "Could not load your orders."}</p></div>
        ) : items === null ? (
          <div className="ord-empty"><p>…</p></div>
        ) : items.length === 0 ? (
          <div className="ord-empty"><Icon n="bagIcon" size={40} /><p>{ar ? "لسه معندكش طلبات" : "No orders yet"}</p><Link className="dbtn solid" href="/#store">{ar ? "تصفّح المنتجات" : "Browse products"}</Link></div>
        ) : (
          <div className="ord-list">
            {items.map((o) => {
              const cur_i = Math.max(0, STEPS.findIndex((s) => s.k === o.status));
              return (
                <article key={o.id} className="ord">
                  <header>
                    <b>{o.num}</b>
                    <span>{new Date(o.createdAt).toLocaleDateString(ar ? "ar-EG" : "en-GB", { dateStyle: "medium" })}</span>
                  </header>
                  <ol className="ord-steps" style={{ ["--p" as any]: cur_i }}>
                    {STEPS.map((s, i) => (
                      <li key={s.k} className={i < cur_i || o.status === "delivered" ? "done" : i === cur_i ? "now" : ""}>
                        <i><Icon n={s.ic} size={26} /></i>
                        <span>{ar ? s.ar : s.en}</span>
                      </li>
                    ))}
                  </ol>
                  <ul className="ord-lines">
                    {o.lines.map((l, i) => <li key={i}><span>{l.title} × {l.qty}</span><span>{l.price * l.qty} {cur}</span></li>)}
                  </ul>
                  <footer><span>{ar ? "الإجمالي" : "Total"}</span><b>{o.total} {cur}</b></footer>
                </article>
              );
            })}
          </div>
        )}
      </main>
      <Footer />
    </>
  );
}
