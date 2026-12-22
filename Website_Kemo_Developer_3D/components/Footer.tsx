"use client";
import { useC } from "@/lib/content";
import Social from "./Social";
import { AdminEye } from "./Admin";

export default function Footer() {
  const c = useC();
  const up = () => {
    const l = (window as any).__lenis;
    if (l) l.scrollTo(0, { duration: 1.4 });
    else window.scrollTo({ top: 0, behavior: "smooth" });
  };
  return (
    <footer className="foot">
      <div className="foot-word" aria-hidden="true">KEMO DEVELOPER</div>
      <div className="foot-grid">
        <p>{c.siteInfo}</p>
        <p>{c.devInfo}</p>
        <Social />
      </div>
      <div className="foot-bar">
        <span>© {new Date().getFullYear()} <b>KEMO DEVELOPER</b> — {c.rights}</span>
        <AdminEye />
        <button className="totop" onClick={up} aria-label={c.up}>
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><path d="M12 19V5M5 12l7-7 7 7" /></svg>
        </button>
      </div>
    </footer>
  );
}
