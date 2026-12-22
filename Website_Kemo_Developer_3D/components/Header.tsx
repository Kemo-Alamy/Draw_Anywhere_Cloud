"use client";
import { useEffect, useState } from "react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { useI18n } from "@/lib/i18n";
import { useC } from "@/lib/content";
import { useAuth } from "@/lib/auth";
import { Icon } from "@/lib/icons";
import AccountMenu from "./AccountMenu";

/** Top bar: logo, section pills, language + account, burger menu on phones.  */
export default function Header() {
  const { lang, setLang, t } = useI18n();
  const c = useC();
  const { user, logout } = useAuth();
  const path = usePathname();
  const home = path === "/";
  const [scrolled, setScrolled] = useState(false);

  useEffect(() => {
    // one anonymous visit ping per browser session
    try {
      if (!sessionStorage.getItem("kemo_v")) {
        sessionStorage.setItem("kemo_v", "1");
        fetch("/api/stats/visit", { method: "POST" }).catch(() => {});
      }
    } catch {}
  }, []);
  useEffect(() => {
    const on = () => setScrolled(window.scrollY > 24);
    on();
    window.addEventListener("scroll", on, { passive: true });
    return () => window.removeEventListener("scroll", on);
  }, []);
  useEffect(() => {
    const close = () => document.body.classList.remove("menu-open");
    const key = (e: KeyboardEvent) => e.key === "Escape" && close();
    const mq = window.matchMedia("(min-width: 901px)");
    mq.addEventListener("change", close);
    window.addEventListener("keydown", key);
    close();
    return () => {
      mq.removeEventListener("change", close);
      window.removeEventListener("keydown", key);
    };
  }, [path]);

  if (path?.startsWith("/lara-ref")) return null;
  const toggle = () => {
    document.body.classList.toggle("menu-open");
  };
  const close = () => document.body.classList.remove("menu-open");
  const href = (id: string) => (home ? (id === "top" ? "#top" : `#${id}`) : id === "top" ? "/" : `/#${id}`);

  return (
    <>
      <div className="menu-backdrop" onClick={close} />
      <header className="hdr" data-s={scrolled || !home ? 1 : 0}>
        <Link href="/" className="logo appear appear--scale" aria-label="KEMO DEVELOPER" onClick={close}>
          <b>KEMO</b>
          <span>DEVELOPER</span>
        </Link>
        <nav id="site-nav" className="nav" aria-label="Primary">
          {c.nav.map((n, i) => (
            <a key={n.id} href={href(n.id)} className="pill appear appear--scale" style={{ ["--d" as any]: `${0.16 + i * 0.12}s` }} onClick={close}>
              {n.label}
            </a>
          ))}
          {/* account actions live inside the menu on phones */}
          <span className="contents min-[901px]:hidden">
            <Link href="/orders" className="pill" onClick={close}>{lang === "ar" ? "تتبع طلبي" : "Track my order"}</Link>
            <Link href="/stats" className="pill" onClick={close}>{c.stLead ? (lang === "ar" ? "الإحصائيات" : "Stats") : "Stats"}</Link>
            <Link href="/comments" className="pill" onClick={close}>{lang === "ar" ? "آراء الزوار" : "Visitors"}</Link>
            {user ? (
              <button className="pill" onClick={() => { logout(); close(); }}>{c.signOut}</button>
            ) : (
              <Link href="/signin" className="pill" onClick={close}>{c.signIn}</Link>
            )}
          </span>
        </nav>
        <div className="hdr-end appear appear--scale" style={{ ["--d" as any]: ".34s" }}>
          <Link href="/orders" className="ico" aria-label={lang === "ar" ? "تتبع طلبي" : "Track my order"} title={lang === "ar" ? "تتبع طلبي" : "Track my order"}><Icon n="track" size={22} /></Link>
          <Link href="/stats" className="ico" aria-label="Stats" title={c.stLead}><Icon n="stats" size={22} /></Link>
          <Link href="/comments" className="ico" aria-label="Comments" title={c.vcLead}><Icon n="forum" size={21} /></Link>
          <button
            onClick={() => setLang(lang === "ar" ? "en" : "ar")}
            aria-label="Language"
            className="btn btn-ghost"
            style={{ height: 40, padding: "0 14px" }}
          >
            {t("lang")}
          </button>
          {user ? (
            <AccountMenu />
          ) : (
            <Link href="/signin" className="btn btn-solid cta-in" style={{ height: 40 }}>{c.signIn}</Link>
          )}
        </div>
        <button className="burger" aria-controls="site-nav" aria-label="Menu" onClick={toggle}>
          <span><i /><i /><i /></span>
        </button>
      </header>
    </>
  );
}
