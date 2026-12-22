"use client";
import { useEffect, useRef, useState } from "react";
import Link from "next/link";
import { useAuth } from "@/lib/auth";
import { useI18n } from "@/lib/i18n";
import { post } from "@/lib/api";
import { Icon } from "@/lib/icons";

/** Round avatar with the first letter of the user's name; opens a small menu (orders, change name, sign out). */
export default function AccountMenu() {
  const { user, name, logout, refresh } = useAuth();
  const { lang } = useI18n();
  const ar = lang === "ar";
  const [open, setOpen] = useState(false);
  const [edit, setEdit] = useState(false);
  const [val, setVal] = useState("");
  const [busy, setBusy] = useState(false);
  const [msg, setMsg] = useState("");
  const box = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!open) return;
    const away = (e: MouseEvent) => { if (box.current && !box.current.contains(e.target as Node)) setOpen(false); };
    const esc = (e: KeyboardEvent) => e.key === "Escape" && setOpen(false);
    document.addEventListener("mousedown", away);
    document.addEventListener("keydown", esc);
    return () => { document.removeEventListener("mousedown", away); document.removeEventListener("keydown", esc); };
  }, [open]);
  useEffect(() => { if (!open) { setEdit(false); setMsg(""); } }, [open]);

  if (!user) return null;
  const letter = (Array.from(name.trim())[0] || "?").toUpperCase();

  const save = async () => {
    if (busy) return;
    const n = val.trim();
    if (n.length < 2) { setMsg(ar ? "الاسم قصير جدًا" : "Name is too short"); return; }
    setBusy(true); setMsg("");
    try {
      const token = await user.getIdToken();
      const r = await post("/api/auth/profile", { name: n }, token);
      if (r.ok) { await refresh(); setEdit(false); setMsg(ar ? "اتغيّر الاسم ✓" : "Name updated ✓"); }
      else setMsg(r.status === 429 ? (ar ? "حاول بعد شوية" : "Try again later") : (ar ? "ماقدرتش أغيّر الاسم" : "Could not change the name"));
    } catch { setMsg(ar ? "حصلت مشكلة، جرّب تاني" : "Something went wrong"); }
    finally { setBusy(false); }
  };

  return (
    <div className="acc" ref={box}>
      <button className="avatar" onClick={() => setOpen((v) => !v)} aria-haspopup="menu" aria-expanded={open} aria-label={ar ? "حسابي" : "My account"}>
        {letter}
      </button>
      {open && (
        <div className="acc-pop" role="menu">
          <div className="acc-who">
            <span className="avatar sm" aria-hidden="true">{letter}</span>
            <div><b>{name}</b><small dir="ltr">{user.email}</small></div>
          </div>
          {edit ? (
            <form className="acc-edit" onSubmit={(e) => { e.preventDefault(); save(); }}>
              <input autoFocus value={val} maxLength={40} onChange={(e) => setVal(e.target.value)} placeholder={ar ? "اسمك الجديد" : "Your new name"} aria-label={ar ? "الاسم" : "Name"} />
              <div>
                <button type="submit" className="acc-save" disabled={busy}>{busy ? "…" : ar ? "حفظ" : "Save"}</button>
                <button type="button" className="acc-cancel" onClick={() => setEdit(false)}>{ar ? "إلغاء" : "Cancel"}</button>
              </div>
            </form>
          ) : (
            <>
              <Link href="/orders" className="acc-item" role="menuitem" onClick={() => setOpen(false)}><Icon n="track" size={20} />{ar ? "تتبع طلباتي" : "Track my orders"}</Link>
              <button className="acc-item" role="menuitem" onClick={() => { setVal(name); setEdit(true); setMsg(""); }}><Icon n="edit" size={20} />{ar ? "تغيير الاسم" : "Change name"}</button>
              <button className="acc-item out" role="menuitem" onClick={() => { setOpen(false); logout(); }}><Icon n="logout" size={20} />{ar ? "تسجيل الخروج" : "Sign out"}</button>
            </>
          )}
          {msg && <p className="acc-msg" role="status">{msg}</p>}
        </div>
      )}
    </div>
  );
}
