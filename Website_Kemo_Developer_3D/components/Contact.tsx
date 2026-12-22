"use client";
import Signature from "./Signature";
import { FormEvent, useEffect, useRef, useState } from "react";
import { useC } from "@/lib/content";
import { useAuth } from "@/lib/auth";
import { post } from "@/lib/api";

export default function Contact() {
  const c = useC();
  const { user } = useAuth();
  const [name, setName] = useState("");
  const [email, setEmail] = useState("");
  const [msg, setMsg] = useState("");
  const [hp, setHp] = useState("");
  const [busy, setBusy] = useState(false);
  const [note, setNote] = useState<{ k: "ok" | "err"; t: string } | null>(null);
  const ta = useRef<HTMLTextAreaElement>(null);

  // prefill from the signed-in account
  useEffect(() => {
    if (user) {
      setName((v) => v || user.displayName || "");
      setEmail((v) => v || user.email || "");
    }
  }, [user]);
  // autosize textarea
  useEffect(() => {
    const t = ta.current;
    if (t) { t.style.height = "auto"; t.style.height = Math.min(t.scrollHeight, 260) + "px"; }
  }, [msg]);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    if (busy) return;
    if (name.trim().length < 2 || !/^\S+@\S+\.\S+$/.test(email.trim()) || msg.trim().length < 10) {
      setNote({ k: "err", t: c.errBad });
      return;
    }
    setBusy(true);
    setNote(null);
    const token = user ? await user.getIdToken().catch(() => undefined) : undefined;
    const r = await post("/api/contact", { name, email, message: msg, hp }, token);
    setBusy(false);
    if (r.ok) {
      setNote({ k: "ok", t: c.sent });
      setMsg("");
    } else setNote({ k: "err", t: r.status === 429 ? c.errBusy : r.status === 400 ? c.errBad : c.errNet });
  };

  const f = (label: string, v: string, node: React.ReactNode) => (
    <div className={"fld" + (v ? " has" : "")}>
      <label>{label}</label>
      {node}
    </div>
  );

  return (
    <section id="contact" className="contact" aria-label="contact">
      <div className="contact-card">
        <div className="contact-info">
          <div className="avail"><i />{c.avail}</div>
          <p>{c.info1}</p>
          <p>{c.info2}</p>
          <Signature />
        </div>
        <form className="contact-form" onSubmit={submit} noValidate>
          {f(c.fName, name, <input value={name} onChange={(e) => setName(e.target.value)} maxLength={40} autoComplete="name" aria-label={c.fName} />)}
          {f(c.fEmail, email, <input dir="ltr" type="email" value={email} onChange={(e) => setEmail(e.target.value)} maxLength={120} autoComplete="email" aria-label={c.fEmail} style={{ textAlign: "start" }} />)}
          {f(c.fMsg, msg, <textarea ref={ta} value={msg} onChange={(e) => setMsg(e.target.value)} maxLength={1500} aria-label={c.fMsg} />)}
          <input className="hp" tabIndex={-1} autoComplete="off" aria-hidden="true" value={hp} onChange={(e) => setHp(e.target.value)} name="website" />
          <button className="send" disabled={busy}>{busy ? c.sending : c.send}</button>
          <div className={"form-note " + (note?.k ?? "")} role="status" aria-live="polite">{note?.t}</div>
        </form>
      </div>
    </section>
  );
}
