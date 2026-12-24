"use client";
import { useEffect, useMemo, useState } from "react";
import { useI18n } from "./i18n";

export type Ver = { v: string; url: string; note?: string; title?: string; sub?: string; body?: string };
export type Item = {
  id: string; title: string; sub: string; tag: string; year: string; body: string;
  image?: string; url?: string; price?: number; demo?: boolean;
  versions?: Ver[];
};

const DEMO = {
  project: {
    ar: ["موقع ثلاثي الأبعاد", "متجر إلكتروني", "لوحة تحكم", "تطبيق ويب", "هوية رقمية", "صفحة هبوط", "معرض أعمال", "منصة حجز"],
    en: ["3D Website", "Online Store", "Admin Dashboard", "Web App", "Digital Identity", "Landing Page", "Portfolio", "Booking Platform"],
  },
  product: {
    ar: ["قالب موقع", "قالب متجر", "حزمة أيقونات", "قالب لوحة تحكم", "قالب هبوط", "حزمة تصميم", "إضافة جاهزة", "خدمة صيانة"],
    en: ["Website Template", "Store Template", "Icon Pack", "Dashboard Template", "Landing Template", "Design Pack", "Ready Plugin", "Maintenance Plan"],
  },
};

/** Placeholder tapes shown until the first real item is added from the admin dashboard. */
export function demoItems(kind: "project" | "product", lang: "ar" | "en"): Item[] {
  return DEMO[kind][lang].map((t, i) => ({
    id: `demo-${kind}-${i}`,
    title: t,
    sub: lang === "ar" ? "مثال مؤقت" : "Placeholder",
    tag: kind === "project" ? (lang === "ar" ? "مشروع" : "Project") : (lang === "ar" ? "منتج" : "Product"),
    year: "",
    body: lang === "ar" ? "ده عنصر تجريبي. هيتبدل بمحتواك الحقيقي أول ما تضيفه من لوحة التحكم." : "A placeholder card. It is replaced by your real content as soon as you add it from the dashboard.",
    price: kind === "product" ? 100 + i * 50 : undefined,
    demo: true,
  }));
}

export function useItems(kind: "project" | "product"): Item[] {
  const { lang } = useI18n();
  const [raw, setRaw] = useState<any[] | null>(null);
  useEffect(() => {
    let off = false;
    const pull = () =>
      fetch(`/api/items?kind=${kind}`, { cache: "no-store" })
        .then((r) => r.json())
        .then((d) => !off && setRaw(Array.isArray(d.items) ? d.items : []))
        .catch(() => !off && setRaw((o) => o ?? []));
    pull();
    // a new card shows up by itself: re-check when the tab is shown again and every minute
    const vis = () => document.visibilityState === "visible" && pull();
    document.addEventListener("visibilitychange", vis);
    const t = setInterval(vis, 60000);
    return () => { off = true; document.removeEventListener("visibilitychange", vis); clearInterval(t); };
  }, [kind]);
  return useMemo(() => {
    if (!raw || !raw.length) return demoItems(kind, lang);
    const en = lang === "en";
    return raw.map((x): Item => {
      const versions: Ver[] | undefined = Array.isArray(x.versions) && x.versions.length
        ? x.versions.map((q: any) => ({
            v: q.v || "", url: q.url, note: q.note || "",
            title: (en && q.titleEn) || q.title || "", sub: (en && q.subEn) || q.sub || "", body: (en && q.bodyEn) || q.body || "",
          }))
        : undefined;
      const last = versions?.[versions.length - 1]; // the newest version's own text is what the card shows
      return {
        id: x.id,
        title: last?.title || (en && x.titleEn) || x.title || "",
        sub: last?.sub || (en && x.subEn) || x.sub || "",
        tag: (en && x.tagEn) || x.tag || "",
        year: String(x.year ?? ""),
        body: last?.body || (en && x.bodyEn) || x.body || "",
        image: x.image,
        url: x.url,
        versions,
        price: typeof x.price === "number" ? x.price : undefined,
      };
    });
  }, [raw, lang, kind]);
}

/** apps (Android / iOS / تطبيق ...) get Download + versions; everything else gets Visit project */
export const isApp = (t: string) => /\bapps?\b|application|android|ios|apk|تطبيق|أبلكيشن|ابلكيشن|أبس|ابس|اب\b|أب\b/i.test(t || "");
