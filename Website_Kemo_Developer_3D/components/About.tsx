"use client";
import { useEffect, useRef } from "react";
import { useC } from "@/lib/content";
import { useI18n } from "@/lib/i18n";
import { useSiteConfig } from "@/lib/siteconfig";
import Social from "./Social";

const clamp = (x: number) => Math.min(1, Math.max(0, x));

/** Pinned scroll story: panels swap as you scroll, the 3D monogram turns, the giant word drifts. */
export default function About() {
  const base = useC();
  const { lang } = useI18n();
  const cfg = useSiteConfig();
  // text edited from the dashboard wins over the built-in copy, panel by panel
  const panels = base.panels.map((d, i) => {
    const o = cfg.about?.[lang]?.[i];
    return o ? { l: [o.l1 || d.l[0], o.l2 || d.l[1]], p: o.p || d.p } : { l: [...d.l], p: d.p };
  });
  const c = { ...base, panels };
  const root = useRef<HTMLElement>(null);
  const N = panels.length;

  useEffect(() => {
    const el = root.current;
    if (!el) return;
    const reduce = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    let raf = 0;
    const apply = () => {
      raf = 0;
      const r = el.getBoundingClientRect();
      const span = Math.max(1, r.height - window.innerHeight);
      const p = clamp(-r.top / span);
      el.style.setProperty("--p", p.toFixed(4));
      const seg = 1 / N;
      for (let i = 0; i < N; i++) {
        const s = i * seg, e = (i + 1) * seg;
        const aIn = i === 0 ? 1 : clamp((p - s + 0.02) / 0.07);
        const aOut = i === N - 1 ? 1 : 1 - clamp((p - e + 0.07) / 0.07);
        const a = reduce ? (p >= s && p < e ? 1 : 0) : aIn * aOut;
        const pn = el.querySelector<HTMLElement>(`[data-i="${i}"]`);
        if (pn) {
          pn.style.setProperty("--a", a.toFixed(3));
          pn.dataset.on = a > 0.5 ? "1" : "0";
        }
      }
    };
    const on = () => { if (!raf) raf = requestAnimationFrame(apply); };
    apply();
    window.addEventListener("scroll", on, { passive: true });
    window.addEventListener("resize", on);
    return () => { window.removeEventListener("scroll", on); window.removeEventListener("resize", on); cancelAnimationFrame(raf); };
  }, [N]);

  return (
    <section id="about" ref={root} className="about" aria-label="about">
      <div className="about-stick">
        <div className="about-bigword" aria-hidden="true">KEMO DEVELOPER</div>
        <div className="about-text">
          {c.panels.map((p, i) => (
            <article key={i} className="panel" data-i={i} data-on={i === 0 ? 1 : 0} style={{ ["--a" as any]: i === 0 ? 1 : 0 }}>
              <h3>
                {p.l.map((line, k) => (
                  <span key={k}><i style={{ ["--k" as any]: k }}>{line}</i></span>
                ))}
              </h3>
              <p>{p.p}</p>
              {i === N - 1 && <Social />}
            </article>
          ))}
        </div>
        <div className="k-stage" aria-hidden="true">
          <div className="k-card">
            <div className="k-ring" />
            <div className="k-letter">K</div>
            <div className="k-tag">{c.kTag}</div>
          </div>
        </div>
      </div>
    </section>
  );
}
