"use client";
import dynamic from "next/dynamic";
import { useEffect } from "react";
import { useC } from "@/lib/content";

const ParticleWave = dynamic(() => import("./ParticleWave"), { ssr: false });

const Icon = {
  cube: (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinejoin="round" strokeLinecap="round">
      <path d="m12 2.500 8.500 4.800v9.400L12 21.500l-8.500-4.800V7.300L12 2.500ZM3.500 7.300 12 12l8.500-4.700M12 12v9.500" />
    </svg>
  ),
  bolt: (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinejoin="round" strokeLinecap="round">
      <path d="M13 2.500 4.500 13.500H11l-1 8 8.500-11H12l1-8Z" />
    </svg>
  ),
  shield: (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinejoin="round" strokeLinecap="round">
      <path d="M12 2.500 4 5.500v6c0 4.800 3.300 8.500 8 10 4.700-1.500 8-5.200 8-10v-6l-8-3Z" />
      <path d="m8.500 12 2.500 2.500 4.500-5" />
    </svg>
  ),
};

export default function Hero() {
  const c = useC();

  // Safety net: if CSS animations are blocked, make sure nothing stays hidden.
  useEffect(() => {
    const els = document.querySelectorAll<HTMLElement>(".appear");
    els.forEach((el) => el.addEventListener("animationend", () => el.classList.add("is-in"), { once: true }));
    let r2 = 0;
    const r1 = requestAnimationFrame(() => {
      r2 = requestAnimationFrame(() => {
        if (!document.getAnimations().some((a) => a.playState === "running" || a.playState === "finished"))
          els.forEach((el) => el.classList.add("is-in"));
      });
    });
    return () => { cancelAnimationFrame(r1); cancelAnimationFrame(r2); };
  }, []);

  return (
    <section id="top" className="hero">
      <ParticleWave />
      <div className="hero-main">
        <div className="hero-copy">
          <div className="badge appear appear--pop" style={{ ["--d" as any]: ".22s" }}>
            <svg viewBox="0 0 24 24"><path d="M12 2.600C12.550 2.600 12.880 3.150 13.080 4.700c.620 4.700 1.520 5.600 6.220 6.220 1.550.2 2.100.530 2.100 1.080s-.550.880-2.100 1.080c-4.700.620-5.600 1.520-6.220 6.220-.2 1.550-.530 2.100-1.080 2.100s-.880-.550-1.080-2.100c-.620-4.700-1.520-5.600-6.220-6.220C3.150 12.880 2.600 12.550 2.600 12s.550-.880 2.100-1.080c4.700-.620 5.600-1.520 6.220-6.220C11.120 3.150 11.450 2.600 12 2.600Z" /></svg>
            {c.badge}
          </div>
          <h1 className="h1">
            <span className="ln appear appear--mask" style={{ ["--d" as any]: ".42s" }}>
              {c.h1a.pre}<em>{c.h1a.em}</em>{c.h1a.post}
            </span>
            <span className="ln appear appear--mask" style={{ ["--d" as any]: ".62s" }}>{c.h1b}</span>
          </h1>
          <p className="lede appear" style={{ ["--d" as any]: ".82s" }}>{c.lede}</p>
          <div className="hero-actions">
            <a href="#contact" className="btn btn-solid appear" style={{ ["--d" as any]: ".96s" }}>{c.cta1}</a>
            <a href="#about" className="btn btn-ghost appear" style={{ ["--d" as any]: "1.1s" }}>{c.cta2}</a>
          </div>
        </div>
      </div>
      <div className="stats">
        {[Icon.cube, Icon.bolt, Icon.shield].map((ic, i) => (
          <div key={i} className="stat appear" style={{ ["--d" as any]: `${1.12 + i * 0.16}s` }}>
            {ic}
            {c.stats[i]}
          </div>
        ))}
      </div>
    </section>
  );
}
