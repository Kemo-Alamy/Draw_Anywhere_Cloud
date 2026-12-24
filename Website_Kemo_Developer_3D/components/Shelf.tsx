"use client";
import { ReactNode, useCallback, useEffect, useMemo, useRef, useState } from "react";
import type { Item } from "@/lib/items";
import { useC } from "@/lib/content";
import { Icon } from "@/lib/icons";

/* Curved-shelf card system (spines on a receding arc, the active one turns to face you,
   a timeline, and a detail sheet that grows out of the cover). Used by Projects and Store. */

const PAL: [string, string][] = [
  ["#c58a50", "#3a2314"],
  ["#e0c9a8", "#4a2d19"],
  ["#8a5a31", "#f3e8d8"],
  ["#a86f3d", "#1d120b"],
  ["#d9b48c", "#6b4425"],
  ["#b8763e", "#2a1a11"],
];
const ink = (i: number) => PAL[i % PAL.length];
const smooth = (x: number) => x * x * (3 - 2 * x);
const clamp = (x: number, a = 0, b = 1) => Math.min(b, Math.max(a, x));
const EASE = "cubic-bezier(.2,.8,.2,1)";

/** Generated cover art (used when an item has no image yet). */
function CoverArt({ it, i }: { it: Item; i: number }) {
  const [a, b] = ink(i);
  const letter = (it.title.trim()[0] || "K").toUpperCase();
  return (
    <div className="cv-art" style={{ background: `radial-gradient(120% 70% at 30% 18%, ${a} 0%, ${b} 78%)`, color: b === "#f3e8d8" ? "#1c120c" : "#f6ead9" }}>
      <i className="cv-ring" style={{ borderColor: a }} />
      <b className="cv-letter">{letter}</b>
      <span className="cv-title">{it.title}</span>
      <span className="cv-badge">{it.price != null ? it.price : it.tag}</span>
    </div>
  );
}

/** Poster for the detail sheet: SVG so the ink-blot mask can reveal it. */
function Poster({ it, i, run }: { it: Item; i: number; run: boolean }) {
  const [a, b] = ink(i);
  const circles = useMemo(
    () => [[150, 330, 0], [340, 600, 120], [250, 120, 220], [90, 760, 300], [400, 250, 360], [260, 860, 420], [230, 470, 180]],
    []
  );
  const refs = useRef<(SVGCircleElement | null)[]>([]);
  useEffect(() => {
    let raf = 0;
    const t0 = performance.now();
    const reduce = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    const tick = (n: number) => {
      const t = n - t0 - 520;
      let done = true;
      circles.forEach((c, k) => {
        const p = reduce ? 1 : clamp((t - c[2]) / 1250);
        if (p < 1) done = false;
        refs.current[k]?.setAttribute("r", String(720 * (1 - Math.pow(1 - p, 3))));
      });
      if (!done) raf = requestAnimationFrame(tick);
    };
    refs.current.forEach((c) => c?.setAttribute("r", "0"));
    if (run) raf = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(raf);
  }, [run, circles, it.id]);
  const uid = `ink-${it.id}`.replace(/[^a-z0-9_-]/gi, "");
  const letter = (it.title.trim()[0] || "K").toUpperCase();
  return (
    <svg className="poster" viewBox="0 0 474 900" preserveAspectRatio="xMidYMid meet">
      <defs>
        <filter id={uid + "f"} x="-20%" y="-20%" width="140%" height="140%">
          <feTurbulence type="fractalNoise" baseFrequency=".011" numOctaves="3" seed="7" result="n" />
          <feDisplacementMap in="SourceGraphic" in2="n" scale="120" xChannelSelector="R" yChannelSelector="G" />
        </filter>
        <mask id={uid + "m"}>
          <g filter={`url(#${uid}f)`} fill="#fff">
            {circles.map((c, k) => (
              <circle key={k} ref={(el) => { refs.current[k] = el; }} cx={c[0]} cy={c[1]} r="0" />
            ))}
          </g>
        </mask>
        <radialGradient id={uid + "g"} cx=".3" cy=".18" r="1.1">
          <stop offset="0" stopColor={a} />
          <stop offset=".78" stopColor={b} />
        </radialGradient>
      </defs>
      <g mask={`url(#${uid}m)`}>
        {it.image ? (
          <image href={it.image} x="0" y="0" width="474" height="900" preserveAspectRatio="xMidYMid slice" />
        ) : (
          <>
            <rect width="474" height="900" fill={`url(#${uid}g)`} />
            <ellipse cx="237" cy="420" rx="300" ry="110" fill="none" stroke={a} strokeWidth="9" transform="rotate(-24 237 420)" opacity=".8" />
            <text x="237" y="520" textAnchor="middle" fontSize="420" fontWeight="900" fill="#f3e8d8" fontFamily="Cairo Variable, sans-serif">{letter}</text>
          </>
        )}
      </g>
    </svg>
  );
}

type Props = {
  items: Item[];
  theme: "dark" | "light";
  actions?: (it: Item, close: () => void, ver: { idx: number | null; set: (n: number | null) => void }) => ReactNode;
  topSlot?: ReactNode;
  /** label of the explore button under the caption (projects); opens the project link, or the detail sheet if it has none */
  explore?: string;
  id: string;
};

export default function Shelf({ items, theme, actions, topSlot, id, explore }: Props) {
  const [actI, setActI] = useState(0);
  const c = useC();
  const N = items.length;
  // a few real cards are shown once each (no repeated copies); the endless loop is only used for many cards
  const wrap = N >= 8;
  const copies = wrap ? Math.max(3, Math.ceil(24 / N)) : 1;
  const M = copies * N;

  const sec = useRef<HTMLElement>(null);
  const shelf = useRef<HTMLDivElement>(null);
  const tapes = useRef<(HTMLDivElement | null)[]>([]);
  const covers = useRef<(HTMLDivElement | null)[]>([]);
  const dot = useRef<HTMLSpanElement>(null);
  const titleMask = useRef<HTMLDivElement>(null);
  const subMask = useRef<HTMLDivElement>(null);
  const metaMask = useRef<HTMLDivElement>(null);
  const S = useRef({ s: 0, T: 0, active: -1, dot: 0 });
  const api = useRef<{ go: (d: number) => void; open: () => void }>({ go: () => {}, open: () => {} });
  const detailOpen = useRef(false);
  const itemsRef = useRef(items);
  itemsRef.current = items;

  const [det, setDet] = useState<{ i: number; rect: DOMRect } | null>(null);
  const [inkRun, setInkRun] = useState(false);
  const sheet = useRef<HTMLDivElement>(null);
  const [shared, setShared] = useState(false);
  const share = async (it: Item) => {
    const link = `${location.origin}/${id ? "#" + id : ""}`;
    const text = [`*${it.title}*`, it.sub ? `_${it.sub}_` : "", "", `🔗 ${link}`].filter((x, i) => x || i === 2).join("\n");
    try {
      if (navigator.share) {
        // the product / project picture first, then name, sub-line and the site link under it
        if (it.image && navigator.canShare) {
          try {
            const blob = await (await fetch(it.image)).blob();
            const file = new File([blob], "kemo-developer.jpg", { type: blob.type || "image/jpeg" });
            if (navigator.canShare({ files: [file] })) { await navigator.share({ files: [file], title: it.title, text }); return; }
          } catch { /* fall back to text + link */ }
        }
        await navigator.share({ title: it.title, text });
        return;
      }
      await navigator.clipboard.writeText(text.replace(/[*_]/g, ""));
      setShared(true); setTimeout(() => setShared(false), 1800);
    } catch { /* cancelled */ }
  };

  /* ───── geometry + loop ───── */
  useEffect(() => {
    const el = sec.current, shelfEl = shelf.current;
    if (!el || !shelfEl) return;
    const reduce = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    const st = S.current;
    const start = wrap ? Math.floor(copies / 2) * N + Math.min(N - 1, Math.floor(N / 2)) : 0;
    if (st.active === -1) { st.s = st.T = start; }
    let H = 400, ws = 67, d = 211, gap = 14, U = 520, W = 1000, cyPx = 300, XS: number[] = [];
    const P = 1400;
    const measure = () => {
      const r = el.getBoundingClientRect();
      W = r.width;
      const vh = window.innerHeight;
      const phone = W <= 767;
      H = phone ? Math.min(0.68 * W, 0.4 * vh) : Math.min(0.47 * vh, 0.33 * W);
      ws = (H * 142) / 840; d = (H * 474) / 900; gap = H * 0.035;
      U = H * (phone ? 1.05 : 1.3);
      cyPx = r.height * (phone ? 0.43 : 0.41);
      el.style.setProperty("--H", H + "px");
      el.style.setProperty("--cy", cyPx + "px");
      el.style.setProperty("--ws", ws + "px");
      el.style.setProperty("--d", d + "px");
      XS = [0];
      for (let u = 0, a = 0; u < U * 3; u += 2) { a += 2 / (1 + Math.pow(u / U, 1.6)); XS.push(a); }
    };
    measure();
    const ro = new ResizeObserver(measure);
    ro.observe(el);

    const scl = (u: number) => 1 / (1 + Math.pow(Math.abs(u) / U, 1.6));
    const xsc = (u: number) => { const a = Math.abs(u) / 2, i = Math.min(XS.length - 2, Math.floor(a)); const v = XS[i] + (XS[i + 1] - XS[i]) * (a - i); return u < 0 ? -v : v; };
    const B = (r: number) => (Math.abs(r) < 1 ? (r + Math.sin(Math.PI * r) / Math.PI) / 2 : Math.sign(r) * 0.5);
    const F = (r: number) => r * (ws + gap) + (d - ws + 1.4 * gap) * B(r);
    const rel = (v: number, s: number) => { if (!wrap) return v - s; let r = (((v - s) % M) + M) % M; if (r >= M / 2) r -= M; return r; };

    const lift = new Float32Array(M);
    const ptr = { x: W / 2, y: 0, in: false, drag: false, moved: false, x0: 0, T0: 0, id: -1 };
    let tiltX = 0, tiltY = 0, idle = 0;

    const swap = (host: HTMLDivElement | null, text: string, dir: number) => {
      if (!host) return;
      const span = document.createElement("span");
      span.textContent = text;
      span.style.cssText = "display:block;grid-area:1/1";
      host.appendChild(span);
      const old = Array.from(host.children).filter((x) => x !== span) as HTMLElement[];
      if (reduce || !old.length) { old.forEach((o) => o.remove()); return; }
      span.animate([{ transform: `translateY(${dir * 105}%)` }, { transform: "translateY(0)" }], { duration: 650, easing: EASE, fill: "both" });
      old.forEach((o) => {
        const a = o.animate([{ transform: getComputedStyle(o).transform }, { transform: `translateY(${-dir * 105}%)` }], { duration: 650, easing: EASE, fill: "both" });
        a.onfinish = () => o.remove();
      });
    };
    const setActive = (i: number, dir: number) => {
      const it = itemsRef.current[i];
      if (!it) return;
      swap(titleMask.current, it.title, dir);
      swap(subMask.current, it.tag || "", dir);
      setActI(i);
    };

    let last = performance.now(), raf = 0, visible = true;
    const io = new IntersectionObserver(([e]) => (visible = e.isIntersecting), { threshold: 0 });
    io.observe(el);

    const frame = (now: number) => {
      raf = requestAnimationFrame(frame);
      if (!visible) { last = now; return; }
      const dt = Math.min(0.05, (now - last) / 1000);
      last = now;
      if (!wrap) st.T = clamp(st.T, 0, N - 1);
      const k = reduce ? 1000 : ptr.drag ? 18 : 5.2;
      st.s += (st.T - st.s) * (1 - Math.exp(-k * dt));
      if (Math.abs(st.T - st.s) < 0.0005) st.s = st.T;
      const act = ((Math.round(st.s) % N) + N) % N;
      if (act !== st.active) {
        const first = st.active === -1;
        const dir = Math.sign(st.T - st.s) || 1;
        st.active = act;
        setActive(act, first ? 0 : dir);
      }
      // dot on the timeline
      const target = N > 1 ? act / (N - 1) : 0.5;
      if (Math.abs(target - st.dot) > 0.5 || reduce) st.dot = target; else st.dot += (target - st.dot) * (1 - Math.exp(-14 * dt));
      if (dot.current) dot.current.style.setProperty("--x", (st.dot * 100).toFixed(3) + "%");

      // pointer → tilt of the open cover
      const r = el.getBoundingClientRect();
      const settled = Math.abs(st.T - st.s) < 0.3 && !detailOpen.current;
      const onCover = ptr.in && settled && Math.abs(ptr.x - W / 2) < 0.55 * d && Math.abs(ptr.y - cyPx) < 0.55 * H;
      const ty = onCover ? clamp((ptr.x - W / 2) / (0.55 * d), -1, 1) * 8 : ptr.in ? ((ptr.x - W / 2) / W) * 4 : 0;
      const tx = onCover ? -clamp((ptr.y - cyPx) / (H / 2), -1, 1) * 5 : 0;
      const ke = reduce ? 1 : 1 - Math.exp(-7 * dt);
      tiltY += (ty - tiltY) * ke;
      tiltX += (tx - tiltX) * ke;
      void r;

      for (let v = 0; v < M; v++) {
        const tp = tapes.current[v];
        if (!tp) continue;
        const rr = rel(v, st.s);
        const o = smooth(Math.max(0, 1 - Math.abs(rr)));
        const u = F(rr);
        if (Math.abs(u) > U * 1.95) { if (tp.style.display !== "none") tp.style.display = "none"; continue; }
        if (tp.style.display === "none") tp.style.display = "";
        const hov = tp.dataset.hover === "1" && Math.abs(rr) > 0.5 ? 1 : 0;
        lift[v] += (hov - lift[v]) * (reduce ? 1 : 1 - Math.exp(-12 * dt));
        const sc = scl(u), kk = 1 / sc;
        const z = P * (1 - kk) + o * H * 0.1;
        const x = xsc(u) * kk;
        const y = (H * 0.5 * (1 - sc) * 0.42 + o * H * 0.012 - lift[v] * H * 0.05) * kk;
        const ry = Math.sign(u) * Math.min(1, Math.abs(u) / U) * 26 * (1 - o) - 90 * o + tiltY * o;
        tp.style.transform = `translate3d(${x.toFixed(2)}px,${y.toFixed(2)}px,${z.toFixed(2)}px) rotateX(${(tiltX * o).toFixed(2)}deg) rotateY(${ry.toFixed(2)}deg)`;
        tp.style.zIndex = String(Math.round(3000 + z));
        tp.style.setProperty("--sp", Math.min(0.6, o * 0.55 + (1 - sc) * 0.32).toFixed(3));
        tp.style.setProperty("--cv", ((1 - o) * 0.82).toFixed(3));
      }
      if (!ptr.drag && idle && now - idle > 160) { idle = 0; st.T = Math.round(st.T); }
    };
    raf = requestAnimationFrame(frame);

    /* inputs */
    const local = (e: PointerEvent | MouseEvent) => { const r = el.getBoundingClientRect(); ptr.x = e.clientX - r.left; ptr.y = e.clientY - r.top; };
    const down = (e: PointerEvent) => {
      if ((e.target as HTMLElement).closest("button,a")) return;
      local(e); ptr.drag = true; ptr.moved = false; ptr.x0 = e.clientX; ptr.T0 = st.T; ptr.id = e.pointerId;
    };
    const move = (e: PointerEvent) => {
      local(e); ptr.in = true;
      if (ptr.drag) {
        const dx = e.clientX - ptr.x0;
        if (Math.abs(dx) > 5) ptr.moved = true;
        if (ptr.moved) st.T = ptr.T0 - dx / (ws + gap);
      }
    };
    const up = () => { if (ptr.drag) { ptr.drag = false; if (ptr.moved) st.T = Math.round(st.T); } };
    const leave = () => { ptr.in = false; };
    const hover = (e: PointerEvent) => {
      const t = (e.target as HTMLElement).closest<HTMLElement>("[data-v]");
      tapes.current.forEach((x) => x && (x.dataset.hover = "0"));
      if (t) t.dataset.hover = "1";
    };
    const wheel = (e: WheelEvent) => {
      if (detailOpen.current || Math.abs(e.deltaX) <= Math.abs(e.deltaY)) return; // vertical wheel scrolls the page
      e.preventDefault();
      st.T += (e.deltaX / (ws + gap)) * 0.5;
      idle = performance.now();
    };
    const click = (e: MouseEvent) => {
      if (ptr.moved) { ptr.moved = false; return; }
      const t = (e.target as HTMLElement).closest<HTMLElement>("[data-v]");
      if (!t) {
        // some browsers do not hit-test the 3D faces: fall back to the cover's screen area
        local(e);
        if (Math.abs(ptr.x - W / 2) < 0.5 * d && Math.abs(ptr.y - cyPx) < 0.5 * H && Math.abs(st.T - st.s) < 0.3) api.current.open();
        return;
      }
      const v = Number(t.dataset.v);
      const rr = rel(v, st.T);
      if (Math.abs(rr) < 0.5) api.current.open();
      else st.T = Math.round(st.T + rr);
    };
    const key = (e: KeyboardEvent) => {
      if (detailOpen.current) return;
      const r = el.getBoundingClientRect();
      if (r.top > innerHeight * 0.6 || r.bottom < innerHeight * 0.4) return;
      if (e.key === "ArrowLeft") st.T -= 1;
      else if (e.key === "ArrowRight") st.T += 1;
    };
    shelfEl.addEventListener("pointerdown", down);
    el.addEventListener("pointermove", move);
    window.addEventListener("pointerup", up);
    el.addEventListener("pointerleave", leave);
    shelfEl.addEventListener("pointerover", hover);
    el.addEventListener("wheel", wheel, { passive: false });
    shelfEl.addEventListener("click", click);
    window.addEventListener("keydown", key);

    api.current.go = (dd) => { st.T = Math.round(st.T) + dd; };
    api.current.open = () => {
      const act = ((Math.round(st.T) % N) + N) % N;
      st.T = Math.round(st.T);
      const cv = covers.current[(((Math.round(st.s) % M) + M) % M)];
      const rect = (cv || shelfEl).getBoundingClientRect();
      detailOpen.current = true;
      setDet({ i: act, rect });
    };

    return () => {
      cancelAnimationFrame(raf);
      ro.disconnect();
      io.disconnect();
      shelfEl.removeEventListener("pointerdown", down);
      el.removeEventListener("pointermove", move);
      window.removeEventListener("pointerup", up);
      el.removeEventListener("pointerleave", leave);
      shelfEl.removeEventListener("pointerover", hover);
      el.removeEventListener("wheel", wheel);
      shelfEl.removeEventListener("click", click);
      window.removeEventListener("keydown", key);
    };
  }, [N, M, copies, wrap]);

  // keep the caption in sync when the items (language / data) change under us
  useEffect(() => {
    S.current.active = -1;
  }, [items]);

  /* ───── detail sheet ───── */
  const inset = (r: DOMRect) => `inset(${r.top}px ${innerWidth - r.right}px ${innerHeight - r.bottom}px ${r.left}px round 3px)`;
  useEffect(() => {
    if (!det || !sheet.current) return;
    const sh = sheet.current;
    const reduce = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    (window as any).__lenis?.stop();
    document.body.style.overflow = "hidden";
    const D = reduce ? 1 : 1050;
    sh.style.visibility = "visible";
    sh.animate([{ clipPath: inset(det.rect) }, { clipPath: "inset(0px 0px 0px 0px round 0px)" }], { duration: D, easing: "cubic-bezier(.76,0,.18,1)", fill: "both" });
    sh.querySelectorAll<HTMLElement>(".dl > * > *").forEach((n, i) =>
      n.animate([{ transform: "translateY(110%)" }, { transform: "translateY(0)" }], { duration: reduce ? 1 : 900, delay: reduce ? 0 : 620 + i * 75, easing: EASE, fill: "both" })
    );
    setInkRun(true);
    const esc = (e: KeyboardEvent) => e.key === "Escape" && closeDetail();
    window.addEventListener("keydown", esc);
    return () => window.removeEventListener("keydown", esc);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [det]);

  const closeDetail = useCallback(() => {
    const sh = sheet.current;
    const finish = () => {
      detailOpen.current = false;
      setInkRun(false);
      setDet(null);
      document.body.style.overflow = "";
      (window as any).__lenis?.start();
    };
    if (!sh) return finish();
    const cv = covers.current[(((Math.round(S.current.s) % M) + M) % M)];
    const rect = cv?.getBoundingClientRect();
    if (!rect || window.matchMedia("(prefers-reduced-motion: reduce)").matches) return finish();
    sh.getAnimations().forEach((a) => a.cancel());
    const a = sh.animate([{ clipPath: "inset(0px 0px 0px 0px round 0px)" }, { clipPath: inset(rect) }], { duration: 850, easing: "cubic-bezier(.76,0,.18,1)", fill: "both" });
    a.onfinish = () => { sh.style.visibility = "hidden"; a.cancel(); finish(); };
  }, [M]);

  const base = det ? items[det.i] : null;
  // which app version's text is being read (null = the newest, the card's own text)
  const [vIdx, setVIdx] = useState<number | null>(null);
  useEffect(() => { setVIdx(null); }, [det?.i]);
  const vv = base && vIdx !== null ? base.versions?.[vIdx] : undefined;
  const cur = base && vv ? { ...base, title: vv.title || base.title, sub: vv.sub || base.sub, body: vv.body || base.body } : base;

  return (
    <section id={id} ref={sec} className={`shelf-sec ${theme}`} aria-label={id}>
      {topSlot}
      <div className="floor" aria-hidden="true" />
      <div className="shelf" ref={shelf}>
        <div className="stage">
          {Array.from({ length: M }, (_, v) => {
            const i = v % N, it = items[i];
            const [a, b] = ink(i);
            return (
              <div key={v} className="tp" data-v={v} ref={(e) => { tapes.current[v] = e; }}>
                <div className="sp" style={{ background: `linear-gradient(90deg, ${b}, ${a} 40%, ${b})`, color: b === "#f3e8d8" ? "#1c120c" : "#f6ead9" }}>
                  <em>{it.price != null ? it.price : it.tag}</em>
                  <span>{it.title}</span>
                  <small>KEMO</small>
                </div>
                <div className="cv" ref={(e) => { covers.current[v] = e; }}>
                  {it.image ? <div className="cv-img" style={{ backgroundImage: `url(${it.image})` }} /> : <CoverArt it={it} i={i} />}
                </div>
              </div>
            );
          })}
        </div>
      </div>

      <div className="cap" aria-live="polite">
        <div className="mask t" ref={titleMask} />
        <div className="mask s" ref={subMask} />
      </div>
      <button className="open-btn" onClick={() => api.current.open()}>{c.openIt}</button>

      <div className="tl" aria-hidden="true" dir="ltr">
        <i className="line" />
        <span className="dot" ref={dot} />
      </div>

      {det && cur && (
        <div className={`detail ${theme}`} ref={sheet} data-lenis-prevent style={{ clipPath: inset(det.rect) }}>
          <button className="dclose" onClick={closeDetail}>{c.close}</button>
          <button className="dshare" onClick={() => share(cur)} aria-label={c.share} title={c.share}>
            <Icon n={shared ? "done" : "share"} size={22} />
            {shared && <em>{c.copied}</em>}
          </button>
          <div className="dgrid">
            <div className="dtext">
              <div className="dl">
                <div className="dsub"><span>{cur.sub}</span></div>
                <h4><span>{cur.title}</span></h4>
                <div className="dmeta"><span>{cur.tag}</span></div>
                <p><span>{cur.body}</span></p>
                <div className="dcredit"><span>{c.credit}</span></div>
                <div className="dact"><div className="dact-in">{actions?.(cur, closeDetail, { idx: vIdx, set: setVIdx })}</div></div>
              </div>
            </div>
            <div className="dpost"><Poster it={cur} i={det.i} run={inkRun} /></div>
          </div>
        </div>
      )}
    </section>
  );
}
