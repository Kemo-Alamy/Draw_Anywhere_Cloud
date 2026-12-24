"use client";
import { useCallback, useEffect, useState } from "react";
import { useAuth } from "@/lib/auth";
import { ADMIN_EMAIL, SOCIALS } from "@/lib/content";
import { Icon, IconName } from "@/lib/icons";
import { isApp } from "@/lib/items";

/* Hidden dashboard: an eye icon (shown only to the admin account) → secret code (checked on the server)
   → a panel to manage projects, products, messages and social links. Arabic only: it is the owner's tool. */

type Tab = "project" | "product" | "about" | "messages" | "orders" | "socials" | "stats";
type Row = Record<string, any>;
const SESSION = "kemo_admin";
type VerRow = { v: string; url: string; note: string; title: string; titleEn: string; sub: string; subEn: string; body: string; bodyEn: string };
const EMPTY_V: VerRow = { v: "", url: "", note: "", title: "", titleEn: "", sub: "", subEn: "", body: "", bodyEn: "" };
const EMPTY = { title: "", titleEn: "", sub: "", subEn: "", tag: "", tagEn: "", body: "", bodyEn: "", year: "", price: "", url: "", image: "" };

export function AdminEye() {
  const { user } = useAuth();
  const [open, setOpen] = useState(false);
  if (!user?.email || user.email.toLowerCase() !== ADMIN_EMAIL) return null;
  return (
    <>
      <button className="eye" onClick={() => setOpen(true)} aria-label="Admin">
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round"><path d="M2 12s3.600-7 10-7 10 7 10 7-3.600 7-10 7S2 12 2 12Z" /><circle cx="12" cy="12" r="3" /></svg>
      </button>
      {open && <Dashboard onClose={() => setOpen(false)} />}
    </>
  );
}

function Dashboard({ onClose }: { onClose: () => void }) {
  const { user } = useAuth();
  const [phase, setPhase] = useState<"check" | "code" | "setup" | "panel" | "denied">("check");
  const [code, setCode] = useState("");
  const [err, setErr] = useState("");
  const [busy, setBusy] = useState(false);
  const [session, setSession] = useState("");

  const call = useCallback(
    async (path: string, body: unknown, sess = session) => {
      const token = await user!.getIdToken();
      const r = await fetch(path, {
        method: "POST",
        headers: { "Content-Type": "application/json", Authorization: `Bearer ${token}`, ...(sess ? { "x-admin-session": sess } : {}) },
        body: JSON.stringify(body),
      });
      return { ok: r.ok, status: r.status, data: (await r.json().catch(() => ({}))) as any };
    },
    [user, session]
  );

  useEffect(() => {
    document.body.style.overflow = "hidden";
    (window as any).__lenis?.stop();
    return () => { document.body.style.overflow = ""; (window as any).__lenis?.start(); };
  }, []);

  useEffect(() => {
    (async () => {
      const s = await call("/api/admin/status", {}, "");
      if (!s.data.admin) return setPhase("denied");
      let saved = "";
      try { saved = sessionStorage.getItem(SESSION) || ""; } catch {}
      if (saved) {
        const t = await call("/api/admin/messages", { action: "list" }, saved);
        if (t.ok) { setSession(saved); return setPhase("panel"); }
      }
      setPhase(s.data.configured ? "code" : "setup");
    })();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const submitCode = async (setup: boolean) => {
    setErr("");
    if (code.length < 6) return setErr("الكود لازم يكون 6 حروف أو أرقام على الأقل.");
    setBusy(true);
    const r = await call("/api/admin/login", { code, setup }, "");
    setBusy(false);
    if (r.ok) {
      try { sessionStorage.setItem(SESSION, r.data.session); } catch {}
      setSession(r.data.session);
      setCode("");
      return setPhase("panel");
    }
    setErr(r.status === 429 ? "محاولات كتير، استنى شوية." : r.status === 401 ? "الكود غلط." : "حصلت مشكلة، جرّب تاني.");
  };

  const out = () => { try { sessionStorage.removeItem(SESSION); } catch {} onClose(); };

  return (
    <div className="adm" data-lenis-prevent role="dialog" aria-modal="true">
      <div className="adm-top">
        <b>KEMO DEVELOPER</b>
        <button className="adm-x" onClick={phase === "panel" ? out : onClose}>{phase === "panel" ? "خروج" : "إغلاق"}</button>
      </div>
      {phase === "check" && <p className="adm-c">...</p>}
      {phase === "denied" && <p className="adm-c">غير مسموح.</p>}
      {(phase === "code" || phase === "setup") && (
        <form className="adm-gate" onSubmit={(e) => { e.preventDefault(); submitCode(phase === "setup"); }}>
          <h3>{phase === "setup" ? "اختار كود الأدمن السري" : "كود الأدمن"}</h3>
          {phase === "setup" && <p>أول مرة: اكتب كود سري (6 حروف أو أرقام على الأقل). هيتخزن مشفّر ومش هيتعرض تاني.</p>}
          <input type="password" autoFocus dir="ltr" value={code} onChange={(e) => setCode(e.target.value)} maxLength={64} autoComplete="off" />
          {err && <div className="adm-err">{err}</div>}
          <button className="adm-btn" disabled={busy}>{busy ? "..." : phase === "setup" ? "حفظ ودخول" : "دخول"}</button>
        </form>
      )}
      {phase === "panel" && <Panel call={(p, b) => call(p, b)} />}
    </div>
  );
}

function Panel({ call }: { call: (p: string, b: unknown) => Promise<{ ok: boolean; status: number; data: any }> }) {
  const [tab, setTab] = useState<Tab>("project");
  const tabs: [Tab, string][] = [["project", "المشاريع"], ["product", "المنتجات"], ["about", "نبذة عني"], ["orders", "الطلبات"], ["messages", "الرسائل"], ["socials", "الروابط"], ["stats", "الأرقام"]];
  return (
    <div className="adm-body">
      <div className="adm-tabs">
        {tabs.map(([k, l]) => (
          <button key={k} className={tab === k ? "on" : ""} onClick={() => setTab(k)}>{l}</button>
        ))}
      </div>
      {(tab === "project" || tab === "product") && <Items key={tab} kind={tab} call={call} />}
      {tab === "orders" && <Orders call={call} />}
      {tab === "messages" && <Messages call={call} />}
      {tab === "about" && <AboutEdit call={call} />}
      {tab === "socials" && <Socials call={call} />}
      {tab === "stats" && <StatsEdit call={call} />}
    </div>
  );
}

function Items({ kind, call }: { kind: "project" | "product"; call: (p: string, b: unknown) => Promise<any> }) {
  const [rows, setRows] = useState<Row[]>([]);
  const [f, setF] = useState<Row>(EMPTY);
  const [id, setId] = useState("");
  const [vers, setVers] = useState<VerRow[]>([]);
  const [msg, setMsg] = useState("");
  const [busy, setBusy] = useState(false);

  const tr = async (text: string) => {
    if (!text.trim()) return "";
    const r = await call("/api/admin/translate", { text, from: "ar" });
    if (!r.ok) throw new Error("tr");
    return String(r.data.text || "");
  };
  const autoTr = async () => {
    setBusy(true); setMsg("بترجم...");
    try {
      const [titleEn, subEn, tagEn, bodyEn] = await Promise.all([tr(f.title), tr(f.sub), tr(f.tag), tr(f.body)]);
      setF((o) => ({ ...o, titleEn: titleEn || o.titleEn, subEn: subEn || o.subEn, tagEn: tagEn || o.tagEn, bodyEn: bodyEn || o.bodyEn }));
      setMsg("اتترجم. راجع النص وعدّله لو حبيت قبل الحفظ.");
    } catch { setMsg("الترجمة مش متاحة دلوقتي، اكتب الإنجليزي يدويًا."); }
    setBusy(false);
  };

  const load = useCallback(async () => {
    const r = await call("/api/admin/items", { action: "list", kind });
    if (r.ok) setRows(r.data.items || []);
  }, [call, kind]);
  useEffect(() => { load(); }, [load]);

  const set = (k: string, v: string) => setF((o) => ({ ...o, [k]: v }));
  const edit = (r: Row) => { setId(r.id); setF({ ...EMPTY, ...r, price: r.price ?? "" }); setVers(Array.isArray(r.versions) ? r.versions.map((q: any) => ({ ...EMPTY_V, ...q })) : []); setMsg(""); window.scrollTo(0, 0); };
  const fresh = () => { setId(""); setF(EMPTY); setVers([]); setMsg(""); };

  const upload = async (file: File) => {
    setMsg("جاري رفع الصورة...");
    const s = await call("/api/admin/sign", {});
    if (!s.ok) return setMsg(s.status === 503 ? "ضيف CLOUDINARY_API_KEY و CLOUDINARY_API_SECRET في Vercel." : "فشل التوقيع.");
    const { cloudName, apiKey, timestamp, folder, signature } = s.data;
    const fd = new FormData();
    fd.append("file", file); fd.append("api_key", apiKey); fd.append("timestamp", String(timestamp)); fd.append("folder", folder); fd.append("signature", signature);
    try {
      const r = await fetch(`https://api.cloudinary.com/v1_1/${cloudName}/image/upload`, { method: "POST", body: fd });
      const j = await r.json();
      if (!j.secure_url) return setMsg("فشل رفع الصورة.");
      // cut to the exact book-cover shape (474:900) around the subject, light and sharp
      set("image", String(j.secure_url).replace("/upload/", "/upload/c_fill,g_auto,w_632,h_1200,f_auto,q_auto/"));
      setMsg("تم رفع الصورة.");
    } catch { setMsg("فشل رفع الصورة."); }
  };

  const save = async () => {
    if (!f.title.trim()) return setMsg("اكتب العنوان.");
    setBusy(true);
    const r = await call("/api/admin/items", { action: "save", kind, id, data: { ...f, versions: vers } });
    setBusy(false);
    if (r.ok) { setMsg("اتحفظ."); fresh(); load(); } else setMsg("مقدرتش أحفظ.");
  };
  const del = async (rid: string) => {
    if (!confirm("متأكد من الحذف؟")) return;
    await call("/api/admin/items", { action: "delete", kind, id: rid });
    if (rid === id) fresh();
    load();
  };

  const F = (k: string, label: string, ltr = false, area = false) => (
    <label className="adm-f">
      <span>{label}</span>
      {area ? <textarea rows={4} value={f[k] ?? ""} onChange={(e) => set(k, e.target.value)} /> : <input dir={ltr ? "ltr" : undefined} value={f[k] ?? ""} onChange={(e) => set(k, e.target.value)} />}
    </label>
  );

  return (
    <div className="adm-split">
      <div className="adm-form">
        <h3>{id ? "تعديل" : "إضافة جديد"}</h3>
        <div className="adm-img">
          {f.image ? <img src={f.image} alt="" /> : <i>بدون صورة</i>}
          <label className="adm-btn ghost">
            رفع صورة
            <input type="file" accept="image/*" hidden onChange={(e) => e.target.files?.[0] && upload(e.target.files[0])} />
          </label>
          {f.image && <button className="adm-btn ghost" onClick={() => set("image", "")}>إزالة</button>}
        </div>
        <div className="adm-grid">
          {F("title", "العنوان (عربي)")}{F("titleEn", "Title (English)", true)}
          {F("sub", "سطر فرعي (عربي)")}{F("subEn", "Subtitle (English)", true)}
          {F("tag", "التصنيف (عربي)")}{F("tagEn", "Tag (English)", true)}
          {F("year", "السنة", true)}
          {kind === "product" ? F("price", "السعر (جنيه)", true) : F("url", "رابط المشروع", true)}
        </div>
        {kind === "project" && (isApp(f.tag) || isApp(f.tagEn)) && (
          <div className="adm-vers">
            <h4>إصدارات التطبيق</h4>
            <p className="adm-c">كل إصدار له اسمه ومواصفاته الخاصة (بيبدأ فاضي). <b>آخر واحد في القائمة هو "أحدث إصدار"</b> وبيظهر نصه على الكارت، والباقي "إصدار قديم" وزائر الموقع يشوف نصه بزرار العين.</p>
            {vers.map((x, i) => {
              const pv = (k: keyof VerRow) => (e: { target: { value: string } }) => setVers((o) => o.map((y, j) => (j === i ? { ...y, [k]: e.target.value } : y)));
              return (
                <div key={i} className="adm-ver">
                  <div className="adm-ver-top">
                    <input dir="ltr" placeholder="1.0" value={x.v} onChange={pv("v")} />
                    <input dir="ltr" placeholder="https://رابط التحميل" value={x.url} onChange={pv("url")} />
                    <button className="d" onClick={() => setVers((o) => o.filter((_, j) => j !== i))}>حذف</button>
                  </div>
                  <input placeholder="اسم هذا الإصدار (عربي)" value={x.title} onChange={pv("title")} />
                  <input dir="ltr" placeholder="Version name (English)" value={x.titleEn} onChange={pv("titleEn")} />
                  <input placeholder="السطر الفرعي (عربي)" value={x.sub} onChange={pv("sub")} />
                  <input dir="ltr" placeholder="Sub line (English)" value={x.subEn} onChange={pv("subEn")} />
                  <textarea placeholder="مواصفات ووصف هذا الإصدار (عربي)" rows={3} value={x.body} onChange={pv("body")} />
                  <textarea dir="ltr" placeholder="Details of this version (English)" rows={3} value={x.bodyEn} onChange={pv("bodyEn")} />
                  <input placeholder="ملاحظة قصيرة (اختياري)" value={x.note} onChange={pv("note")} />
                  {i === vers.length - 1 && <em>أحدث إصدار: اسمه ومواصفاته هما اللي بيظهروا على الكارت</em>}
                </div>
              );
            })}
            <button className="adm-btn ghost" onClick={() => setVers((o) => [...o, { ...EMPTY_V }])}>+ إضافة إصدار جديد</button>
          </div>
        )}
        {F("body", "الوصف (عربي)", false, true)}
        {F("bodyEn", "Description (English)", true, true)}
        {msg && <div className="adm-msg">{msg}</div>}
        <div className="adm-row">
          <button className="adm-btn ghost" onClick={autoTr} disabled={busy}>ترجم تلقائي (عربي ← إنجليزي)</button>
          <button className="adm-btn" onClick={save} disabled={busy}>{busy ? "..." : "حفظ"}</button>
          {id && <button className="adm-btn ghost" onClick={fresh}>إلغاء التعديل</button>}
        </div>
      </div>
      <div className="adm-list">
        <h3>الموجود ({rows.length})</h3>
        {rows.map((r) => (
          <div key={r.id} className="adm-item">
            {r.image ? <img src={r.image} alt="" /> : <i />}
            <div><b>{r.title}</b><small>{[r.year, r.tag, r.price != null ? `${r.price} ج.م` : ""].filter(Boolean).join(" · ")}</small></div>
            <button onClick={() => edit(r)}>تعديل</button>
            <button className="d" onClick={() => del(r.id)}>حذف</button>
          </div>
        ))}
        {!rows.length && <p className="adm-c">لسه مفيش عناصر. اللي هيظهر للزوار دلوقتي كروت تجريبية.</p>}
      </div>
    </div>
  );
}

const ST: { k: string; ic: IconName; l: string }[] = [
  { k: "preparing", ic: "box", l: "جاري التجهيز" },
  { k: "delivering", ic: "ship", l: "جاري التسليم" },
  { k: "delivered", ic: "done", l: "تم التسليم" },
];

function Orders({ call }: { call: (p: string, b: unknown) => Promise<any> }) {
  const [rows, setRows] = useState<Row[]>([]);
  const [q, setQ] = useState("");
  const [flt, setFlt] = useState("all");
  const load = useCallback(async () => { const r = await call("/api/admin/orders", { action: "list" }); if (r.ok) setRows(r.data.items || []); }, [call]);
  useEffect(() => { load(); }, [load]);
  const needle = q.trim().toLowerCase().replace(/^#/, "");
  const shown = rows.filter((o) => (flt === "all" || o.status === flt) && (!needle || String(o.num).toLowerCase().includes(needle) || String(o.email || "").toLowerCase().includes(needle) || String(o.name || "").toLowerCase().includes(needle)));
  return (
    <div className="ao">
      <div className="ao-bar">
        <label className="ao-search">
          <Icon n="receipt" size={20} />
          <input dir="ltr" value={q} onChange={(e) => setQ(e.target.value)} placeholder="ابحث بكود الطلب  KD-123456" />
          {q && <button onClick={() => setQ("")} aria-label="x">×</button>}
        </label>
        <div className="ao-flt">
          {[{ k: "all", l: "الكل" }, ...ST].map((s) => (
            <button key={s.k} className={flt === s.k ? "on" : ""} onClick={() => setFlt(s.k)}>
              {s.l} <small>{s.k === "all" ? rows.length : rows.filter((o) => o.status === s.k).length}</small>
            </button>
          ))}
        </div>
      </div>
      <div className="ao-grid">
        {shown.map((o) => {
          const cur = Math.max(0, ST.findIndex((s) => s.k === o.status));
          return (
            <article key={o.id} className="ao-card">
              <header>
                <b dir="ltr">{o.num}</b>
                <small>{new Date(o.createdAt).toLocaleString("ar-EG")}</small>
              </header>
              <div className="ao-who"><Icon n="person" size={18} /> {o.name} · <a dir="ltr" href={`mailto:${o.email}`}>{o.email}</a></div>
              <ul>{(o.lines || []).map((l: any, i: number) => <li key={i}><span>{l.title} × {l.qty}</span><span>{l.qty * l.price} ج.م</span></li>)}</ul>
              <div className="ao-total"><span>الإجمالي</span><b>{o.total} ج.م</b></div>
              <div className="ao-steps">
                {ST.map((s, i) => (
                  <button key={s.k} className={i < cur ? "done" : i === cur ? "now" : ""} onClick={async () => { if (s.k !== o.status) { await call("/api/admin/orders", { action: "status", id: o.id, status: s.k }); load(); } }}>
                    <i><Icon n={s.ic} size={22} /></i><span>{s.l}</span>
                  </button>
                ))}
              </div>
              <button className="ao-del" onClick={async () => { if (confirm("حذف الطلب؟")) { await call("/api/admin/orders", { action: "delete", id: o.id }); load(); } }}><Icon n="del" size={18} /> حذف الطلب</button>
            </article>
          );
        })}
      </div>
      {!shown.length && <p className="adm-c">{rows.length ? "مفيش طلب بالكود ده." : "مفيش طلبات لسه."}</p>}
    </div>
  );
}

function Messages({ call }: { call: (p: string, b: unknown) => Promise<any> }) {
  const [rows, setRows] = useState<Row[]>([]);
  const load = useCallback(async () => { const r = await call("/api/admin/messages", { action: "list" }); if (r.ok) setRows(r.data.items || []); }, [call]);
  useEffect(() => { load(); }, [load]);
  return (
    <div className="adm-list wide">
      <h3>الرسائل ({rows.length})</h3>
      {rows.map((m) => (
        <div key={m.id} className={"adm-msgcard" + (m.read ? "" : " new")}>
          <div className="top"><b>{m.name}</b><a dir="ltr" href={`mailto:${m.email}`}>{m.email}</a><small>{new Date(m.createdAt).toLocaleString("ar-EG")}</small></div>
          <p>{m.message}</p>
          <div className="adm-row">
            {!m.read && <button className="adm-btn ghost" onClick={async () => { await call("/api/admin/messages", { action: "read", id: m.id }); load(); }}>تمت القراءة</button>}
            <a className="adm-btn ghost" href={`mailto:${m.email}`}>رد</a>
            <button className="adm-btn ghost" onClick={async () => { if (confirm("حذف الرسالة؟")) { await call("/api/admin/messages", { action: "delete", id: m.id }); load(); } }}>حذف</button>
          </div>
        </div>
      ))}
      {!rows.length && <p className="adm-c">مفيش رسائل.</p>}
    </div>
  );
}

function Socials({ call }: { call: (p: string, b: unknown) => Promise<any> }) {
  const [v, setV] = useState<Record<string, string>>({});
  const [msg, setMsg] = useState("");
  useEffect(() => { call("/api/admin/config", { action: "get" }).then((r) => r.ok && setV(r.data.socials || {})); }, [call]);
  const save = async () => { const r = await call("/api/admin/config", { action: "save", socials: v }); setMsg(r.ok ? "اتحفظ." : "مقدرتش أحفظ."); };
  return (
    <div className="adm-form" style={{ maxWidth: 640 }}>
      <h3>روابط السوشيال</h3>
      <p className="adm-c" style={{ textAlign: "start" }}>اكتب الرابط كامل (https://...). الخانة الفاضية بتتخفي من الموقع، ولو سيبت واتساب أو الإيميل فاضيين بيرجعوا للقيم الأساسية.</p>
      {SOCIALS.map((s) => (
        <label key={s.id} className="adm-f">
          <span>{s.label}</span>
          <input dir="ltr" placeholder={s.href || "https://"} value={v[s.id] ?? ""} onChange={(e) => setV((o) => ({ ...o, [s.id]: e.target.value }))} />
        </label>
      ))}
      {msg && <div className="adm-msg">{msg}</div>}
      <button className="adm-btn" onClick={save}>حفظ</button>
    </div>
  );
}

function StatsEdit({ call }: { call: (p: string, b: unknown) => Promise<any> }) {
  const [d, setD] = useState<any>(null);
  useEffect(() => { call("/api/admin/orders", { action: "summary" }).then((r) => r.ok && setD(r.data)); }, [call]);
  if (!d) return <p className="adm-c">...</p>;
  const egp = (n: number) => `${Number(n).toLocaleString("en-US")} ج.م`;
  const cards: [IconName, string, string, string?][] = [
    ["trend", "إجمالي المبيعات (المُسلَّمة)", egp(d.revenue), "gold"],
    ["receipt", "عدد الطلبات", String(d.orders)],
    ["group", "عدد العملاء", String(d.customers)],
    ["ship", "قيد التنفيذ (مبلغ)", egp(d.pending)],
    ["bagIcon", "متوسط الطلب", egp(d.avg)],
    ["eye", "الزيارات", String(d.visits)],
  ];
  const maxD = Math.max(1, ...d.days.map((x: any) => x.orders));
  const maxT = Math.max(1, ...d.top.map((x: any) => x.qty));
  return (
    <div className="as">
      <div className="as-cards">
        {cards.map(([ic, l, v, c]) => (
          <div key={l} className={"as-card " + (c || "")}><Icon n={ic} size={26} /><b>{v}</b><span>{l}</span></div>
        ))}
      </div>
      <div className="as-split">
        <div className="as-box">
          <h3>حالة الطلبات</h3>
          <div className="as-st">
            {ST.map((s) => <div key={s.k}><i><Icon n={s.ic} size={22} /></i><b>{d.by[s.k] || 0}</b><span>{s.l}</span></div>)}
          </div>
        </div>
        <div className="as-box">
          <h3>طلبات آخر 7 أيام</h3>
          <div className="as-chart">
            {d.days.map((x: any) => (
              <div key={x.t}><u style={{ height: `${(x.orders / maxD) * 100}%` }}><em>{x.orders || ""}</em></u><small>{new Date(x.t).toLocaleDateString("ar-EG", { weekday: "short" })}</small></div>
            ))}
          </div>
        </div>
      </div>
      {!!d.top.length && (
        <div className="as-box">
          <h3>الأكثر مبيعًا</h3>
          {d.top.map((t: any) => (
            <div key={t.title} className="as-bar"><span>{t.title}</span><i><u style={{ width: `${(t.qty / maxT) * 100}%` }} /></i><b>{t.qty} · {egp(t.sum)}</b></div>
          ))}
        </div>
      )}
    </div>
  );
}

const NAMES = ["اللوحة الأولى", "اللوحة التانية", "اللوحة التالتة (وتحتها أيقونات السوشيال)"];
type P3 = { l1: string; l2: string; p: string }[];
const blank = (): P3 => [0, 1, 2].map(() => ({ l1: "", l2: "", p: "" }));

function AboutEdit({ call }: { call: (p: string, b: unknown) => Promise<any> }) {
  const [v, setV] = useState<{ ar: P3; en: P3 }>({ ar: blank(), en: blank() });
  const [msg, setMsg] = useState("");
  useEffect(() => {
    call("/api/admin/config", { action: "getAbout" }).then((r) => {
      if (!r.ok) return;
      const fill = (a: any): P3 => blank().map((d, i) => ({ ...d, ...(a?.[i] || {}) }));
      setV({ ar: fill(r.data.about?.ar), en: fill(r.data.about?.en) });
    });
  }, [call]);
  const set = (lang: "ar" | "en", i: number, k: "l1" | "l2" | "p", val: string) =>
    setV((o) => ({ ...o, [lang]: o[lang].map((x, j) => (j === i ? { ...x, [k]: val } : x)) }));
  const autoTr = async () => {
    setMsg("بترجم...");
    try {
      const one = async (t: string) => {
        if (!t.trim()) return "";
        const r = await call("/api/admin/translate", { text: t, from: "ar" });
        if (!r.ok) throw new Error("tr");
        return String(r.data.text || "");
      };
      const en = await Promise.all(v.ar.map(async (x, i) => ({ l1: (await one(x.l1)) || v.en[i].l1, l2: (await one(x.l2)) || v.en[i].l2, p: (await one(x.p)) || v.en[i].p })));
      setV((o) => ({ ...o, en }));
      setMsg("اتترجم. راجع واضغط حفظ.");
    } catch { setMsg("الترجمة مش متاحة دلوقتي."); }
  };
  const save = async () => { const r = await call("/api/admin/config", { action: "saveAbout", about: v }); setMsg(r.ok ? "اتحفظ. الموقع بيتحدّث خلال دقيقة." : "مقدرتش أحفظ."); };
  return (
    <div className="adm-form" style={{ maxWidth: 900 }}>
      <h3>نصوص قسم "نبذة عني"</h3>
      <p className="adm-c" style={{ textAlign: "start" }}>الخانة الفاضية بترجع للنص الأصلي. كل لوحة ليها سطرين للعنوان وفقرة.</p>
      {[0, 1, 2].map((i) => (
        <div key={i} className="adm-grid" style={{ borderTop: "1px solid rgba(28,18,12,.12)", paddingTop: 14 }}>
          <b style={{ gridColumn: "1 / -1" }}>{NAMES[i]}</b>
          {(["ar", "en"] as const).map((lang) => (
            <div key={lang} style={{ display: "grid", gap: 8 }}>
              <label className="adm-f"><span>{lang === "ar" ? "العنوان - سطر 1 (عربي)" : "Title line 1 (English)"}</span><input dir={lang === "en" ? "ltr" : undefined} value={v[lang][i].l1} onChange={(e) => set(lang, i, "l1", e.target.value)} /></label>
              <label className="adm-f"><span>{lang === "ar" ? "العنوان - سطر 2 (عربي)" : "Title line 2 (English)"}</span><input dir={lang === "en" ? "ltr" : undefined} value={v[lang][i].l2} onChange={(e) => set(lang, i, "l2", e.target.value)} /></label>
              <label className="adm-f"><span>{lang === "ar" ? "الفقرة (عربي)" : "Paragraph (English)"}</span><textarea rows={4} dir={lang === "en" ? "ltr" : undefined} value={v[lang][i].p} onChange={(e) => set(lang, i, "p", e.target.value)} /></label>
            </div>
          ))}
        </div>
      ))}
      {msg && <div className="adm-msg">{msg}</div>}
      <div className="adm-row">
        <button className="adm-btn ghost" onClick={autoTr}>ترجم تلقائي (عربي ← إنجليزي)</button>
        <button className="adm-btn" onClick={save}>حفظ</button>
      </div>
    </div>
  );
}
