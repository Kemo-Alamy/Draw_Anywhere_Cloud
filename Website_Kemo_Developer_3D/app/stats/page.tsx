"use client";
import { useEffect, useRef, useState } from "react";
import Footer from "@/components/Footer";
import { useC } from "@/lib/content";
import { Icon, IconName } from "@/lib/icons";

type S = { visits: number; sales: number; clients: number; projects: number; products: number; likes: number; comments: number; top: { title: string; likes: number }[] };

function Count({ to }: { to: number }) {
  const [v, setV] = useState(0);
  const ref = useRef<HTMLSpanElement>(null);
  useEffect(() => {
    const reduce = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    if (reduce || !to) return setV(to);
    let raf = 0;
    const t0 = performance.now();
    const tick = (n: number) => {
      const p = Math.min(1, (n - t0) / 1400);
      setV(Math.round(to * (1 - Math.pow(1 - p, 3))));
      if (p < 1) raf = requestAnimationFrame(tick);
    };
    raf = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(raf);
  }, [to]);
  return <span ref={ref}>{v.toLocaleString("en-US")}</span>;
}

export default function StatsPage() {
  const c = useC();
  const [s, setS] = useState<S | null>(null);
  useEffect(() => { fetch("/api/stats").then((r) => r.json()).then(setS).catch(() => {}); }, []);
  const cards: [IconName, keyof S, string][] = [
    ["eye", "visits", c.stVisits], ["work", "projects", c.stProjects], ["bag", "products", c.stProducts],
    ["heartFill", "likes", c.stLikes], ["chat", "comments", c.stComments], ["trend", "sales", c.stSales], ["group", "clients", c.stClients],
  ];
  const max = Math.max(1, ...(s?.top.map((t) => t.likes) ?? [1]));
  return (
    <>
      <main className="pg dark">
        <p className="pg-lead">{c.stLead}</p>
        <div className="st-grid">
          {cards.map(([ic, k, label], i) => (
            <div key={k} className="st-card" style={{ ["--i" as any]: i }}>
              <Icon n={ic} size={30} />
              <b>{s ? <Count to={s[k] as number} /> : "—"}</b>
              <span>{label}</span>
            </div>
          ))}
        </div>
        {!!s?.top.length && (
          <div className="st-top">
            <h2>{c.stTop}</h2>
            {s.top.map((t) => (
              <div key={t.title} className="st-bar">
                <span>{t.title}</span>
                <i><u style={{ width: `${(t.likes / max) * 100}%` }} /></i>
                <b>{t.likes}</b>
              </div>
            ))}
          </div>
        )}
      </main>
      <Footer />
    </>
  );
}
