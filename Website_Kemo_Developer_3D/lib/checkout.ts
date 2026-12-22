"use client";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { useAuth } from "./auth";
import { useI18n } from "./i18n";
import { useCart, Line, waLink } from "./cart";
import { post } from "./api";

type Created = { num: string; total: number; lines: Line[]; createdAt: number; name: string; email: string };

/** Detailed, sectioned WhatsApp message for the owner. */
export function orderText(o: Created, ar: boolean) {
  const cur = ar ? "ج.م" : "EGP";
  const d = new Date(o.createdAt).toLocaleString(ar ? "ar-EG" : "en-GB", { dateStyle: "medium", timeStyle: "short" });
  const bar = "━━━━━━━━━━━━━━━━━━";
  const items = o.lines.map((l, i) => `${i + 1}. ${l.title}\n    ${l.qty} × ${l.price} = ${l.qty * l.price} ${cur}`).join("\n");
  const n = o.lines.reduce((a, l) => a + l.qty, 0);
  return ar
    ? `🛒 *طلب جديد — KEMO DEVELOPER*\n${bar}\n🔖 *رقم الطلب:* ${o.num}\n📅 *التاريخ:* ${d}\n\n👤 *بيانات العميل*\n${bar}\n• الاسم: ${o.name}\n• الإيميل: ${o.email}\n\n📦 *المنتجات (${n})*\n${bar}\n${items}\n\n💰 *الحساب*\n${bar}\n• الإجمالي: *${o.total} ${cur}*\n\n⏳ *الحالة:* جاري التجهيز\n${bar}\nبرجاء تأكيد الطلب وتحديد طريقة الدفع والتسليم 🙏`
    : `🛒 *New order — KEMO DEVELOPER*\n${bar}\n🔖 *Order no:* ${o.num}\n📅 *Date:* ${d}\n\n👤 *Customer*\n${bar}\n• Name: ${o.name}\n• Email: ${o.email}\n\n📦 *Items (${n})*\n${bar}\n${items}\n\n💰 *Summary*\n${bar}\n• Total: *${o.total} ${cur}*\n\n⏳ *Status:* Preparing\n${bar}\nPlease confirm the order and the payment/delivery method 🙏`;
}

export function useCheckout() {
  const { user } = useAuth();
  const { lang } = useI18n();
  const cart = useCart();
  const router = useRouter();
  const [busy, setBusy] = useState(false);
  const [err, setErr] = useState("");
  const ar = lang === "ar";
  const go = async (lines: Line[], clearAfter: boolean) => {
    if (busy) return;
    if (!user) { router.push("/signin"); return; }
    setBusy(true); setErr("");
    // Open the tab synchronously so mobile browsers do not block it.
    const w = window.open("about:blank", "_blank");
    const token = await user.getIdToken().catch(() => "");
    const r = await post<Created & { error?: string }>("/api/orders", { action: "create", lines }, token);
    setBusy(false);
    if (!r.ok || !r.data.num) {
      w?.close();
      setErr(ar ? "مقدرتش أسجل الطلب، جرّب تاني." : "Could not place the order, try again.");
      return;
    }
    const url = waLink(orderText(r.data, ar));
    if (w) w.location.href = url; else window.location.href = url;
    if (clearAfter) cart.clear();
    router.push("/orders");
  };
  return { go, busy, err };
}
