"use client";
import { useEffect } from "react";

/** Lenis smooth scrolling (skipped for reduced motion). Same-page #anchors glide too. */
export default function SmoothScroll() {
  useEffect(() => {
    if (window.matchMedia("(prefers-reduced-motion: reduce)").matches) return;
    let raf = 0;
    let lenis: any;
    let dead = false;
    const onAnchor = (e: MouseEvent) => {
      const a = (e.target as HTMLElement).closest?.('a[href^="#"]') as HTMLAnchorElement | null;
      if (!a || !lenis) return;
      const id = a.getAttribute("href")!.slice(1);
      const target = id ? document.getElementById(id) : document.documentElement;
      if (!target) return;
      e.preventDefault();
      lenis.scrollTo(id === "top" || !id ? 0 : target, { duration: 1.5 });
    };
    import("lenis").then(({ default: Lenis }) => {
      if (dead) return;
      lenis = new Lenis({ lerp: 0.09, smoothWheel: true });
      (window as any).__lenis = lenis;
      document.addEventListener("click", onAnchor);
      const loop = (t: number) => {
        lenis.raf(t);
        raf = requestAnimationFrame(loop);
      };
      raf = requestAnimationFrame(loop);
    });
    return () => {
      dead = true;
      document.removeEventListener("click", onAnchor);
      cancelAnimationFrame(raf);
      lenis?.destroy();
      (window as any).__lenis = undefined;
    };
  }, []);
  return null;
}
