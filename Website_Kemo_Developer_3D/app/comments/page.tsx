"use client";
import { useCallback, useEffect, useState } from "react";
import Link from "next/link";
import Footer from "@/components/Footer";
import { useC } from "@/lib/content";
import { useAuth } from "@/lib/auth";
import { Icon } from "@/lib/icons";

type Cm = { id: string; name: string; text: string; uid: string; createdAt: number };

export default function CommentsPage() {
  const c = useC();
  const { user } = useAuth();
  const [items, setItems] = useState<Cm[]>([]);
  const [me, setMe] = useState<{ uid: string; admin: boolean } | null>(null);
  const [text, setText] = useState("");
  const [note, setNote] = useState("");

  const call = useCallback(async (body?: unknown) => {
    const token = user ? await user.getIdToken().catch(() => "") : "";
    const r = await fetch("/api/vcomments", {
      method: body ? "POST" : "GET",
      headers: { ...(token ? { Authorization: `Bearer ${token}` } : {}), ...(body ? { "Content-Type": "application/json" } : {}) },
      body: body ? JSON.stringify(body) : undefined,
    });
    return { ok: r.ok, status: r.status, d: (await r.json().catch(() => ({}))) as any };
  }, [user]);
  const load = useCallback(async () => { const r = await call(); if (r.ok) { setItems(r.d.items || []); setMe(r.d.me || null); } }, [call]);
  useEffect(() => { load(); }, [load]);

  const send = async () => {
    if (!user) return setNote(c.cmtLogin);
    if (text.trim().length < 2) return;
    const r = await call({ text });
    if (r.ok) { setText(""); setNote(""); load(); } else setNote(r.status === 429 ? c.cmtRate : c.cmtLogin);
  };
  const del = async (id: string) => { await call({ action: "delete", id }); load(); };

  return (
    <>
      <main className="pg light">
        <p className="pg-lead">{c.vcLead}</p>
        <div className="vc-form">
          <textarea value={text} maxLength={500} placeholder={c.cmtPh.replace("...", "")} onChange={(e) => setText(e.target.value)} rows={3} />
          <div className="vc-row">
            {note && (user ? <span>{note}</span> : <Link href="/signin">{note}</Link>)}
            <button onClick={send}><Icon n="send" size={20} /> {c.cmtSend}</button>
          </div>
        </div>
        <div className="vc-list">
          {items.map((m) => (
            <article key={m.id} className="vc-card">
              <div className="vc-av">{m.name.trim()[0]?.toUpperCase()}</div>
              <div>
                <b>{m.name}</b>
                <small>{new Date(m.createdAt).toLocaleDateString()}</small>
                <p>{m.text}</p>
              </div>
              {me && (me.uid === m.uid || me.admin) && <button onClick={() => del(m.id)} aria-label={c.del}><Icon n="del" size={19} /></button>}
            </article>
          ))}
          {!items.length && <p className="eng-none">{c.cmtNone}</p>}
        </div>
      </main>
      <Footer />
    </>
  );
}
