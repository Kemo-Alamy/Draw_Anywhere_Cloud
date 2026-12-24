"use client";
import { useCallback, useEffect, useState } from "react";
import Shelf from "./Shelf";
import { useItems, Item, Ver, isApp } from "@/lib/items";
import { useC } from "@/lib/content";
import { useAuth } from "@/lib/auth";
import { Icon } from "@/lib/icons";

type Cm = { id: string; name: string; text: string; uid: string; createdAt: number };

function Engage({ it }: { it: Item }) {
  const c = useC();
  const { user } = useAuth();
  const [likes, setLikes] = useState(0);
  const [liked, setLiked] = useState(false);
  const [cms, setCms] = useState<Cm[]>([]);
  const [me, setMe] = useState<{ uid: string; admin: boolean } | null>(null);
  const [text, setText] = useState("");
  const [note, setNote] = useState("");
  const [open, setOpen] = useState(false);

  const call = useCallback(async (method: "GET" | "POST", body?: unknown) => {
    const token = user ? await user.getIdToken().catch(() => "") : "";
    const h: Record<string, string> = token ? { Authorization: `Bearer ${token}` } : {};
    if (method === "POST") h["Content-Type"] = "application/json";
    const r = await fetch(method === "GET" ? `/api/engage?id=${it.id}` : "/api/engage", { method, headers: h, body: body ? JSON.stringify(body) : undefined });
    return { ok: r.ok, status: r.status, d: await r.json().catch(() => ({})) as any };
  }, [it.id, user]);

  const load = useCallback(async () => {
    const r = await call("GET");
    if (r.ok) { setLikes(r.d.likes || 0); setLiked(!!r.d.liked); setCms(r.d.comments || []); setMe(r.d.me || null); }
  }, [call]);
  useEffect(() => { if (!it.demo) load(); }, [it.demo, load]);

  if (it.demo) return null;
  const like = async () => {
    if (!user) return setNote(c.cmtLogin);
    const r = await call("POST", { action: "like", id: it.id });
    if (r.ok) { setLiked(r.d.liked); setLikes(r.d.likes); setNote(""); } else setNote(r.status === 429 ? c.cmtRate : c.cmtLogin);
  };
  const send = async () => {
    if (!user) return setNote(c.cmtLogin);
    if (text.trim().length < 2) return;
    const r = await call("POST", { action: "comment", id: it.id, text });
    if (r.ok) { setText(""); setNote(""); load(); } else setNote(r.status === 429 ? c.cmtRate : c.cmtLogin);
  };
  const del = async (cid: string) => { await call("POST", { action: "delete", id: it.id, cid }); load(); };

  return (
    <div className="eng">
      <div className="eng-bar">
        <button className={"eng-b" + (liked ? " on" : "")} onClick={like} aria-pressed={liked} aria-label={c.like}>
          <Icon n={liked ? "heartFill" : "heart"} size={24} /> <b>{likes}</b>
        </button>
        <button className="eng-b" onClick={() => setOpen((v) => !v)} aria-expanded={open} aria-label={c.comments}>
          <Icon n="chat" size={22} /> <b>{cms.length}</b>
        </button>
        {note && <span className="eng-n">{note}</span>}
      </div>
      {open && (
        <div className="eng-box">
          <div className="eng-in">
            <input value={text} maxLength={400} placeholder={c.cmtPh} onChange={(e) => setText(e.target.value)} onKeyDown={(e) => e.key === "Enter" && send()} />
            <button onClick={send} aria-label={c.cmtSend}><Icon n="send" size={20} /></button>
          </div>
          {cms.map((m) => (
            <div key={m.id} className="eng-c">
              <b>{m.name}</b>
              <p>{m.text}</p>
              {me && (me.uid === m.uid || me.admin) && <button onClick={() => del(m.id)} aria-label={c.del}><Icon n="del" size={18} /></button>}
            </div>
          ))}
          {!cms.length && <p className="eng-none">{c.cmtNone}</p>}
        </div>
      )}
    </div>
  );
}

function Downloads({ it, ver }: { it: Item; ver: { idx: number | null; set: (n: number | null) => void } }) {
  const c = useC();
  const vs: Ver[] = it.versions?.length ? it.versions : it.url ? [{ v: "", url: it.url, note: "" }] : [];
  if (!vs.length) return null;
  const many = vs.length > 1;
  return (
    <div className="vers">
      {vs.map((x, k) => ({ x, k })).reverse().map(({ x, k }, i) => (
        <div key={k} className={"ver" + (i === 0 ? " latest" : "")}>
          <div className="ver-row">
            <a className={"dbtn" + (i === 0 ? " solid" : "")} href={x.url} target="_blank" rel="noopener noreferrer">
              {c.download}{x.v ? ` ${c.ver} ${x.v}` : ""}
            </a>
            {many && (
              <button className={"ver-eye" + ((ver.idx ?? vs.length - 1) === k ? " on" : "")} onClick={() => ver.set(k === vs.length - 1 ? null : ver.idx === k ? null : k)} aria-label={c.verInfo} title={c.verInfo}>
                <Icon n="eye" size={22} />
              </button>
            )}
          </div>
          <small>{i === 0 ? c.latestV : c.oldV}{x.note ? ` · ${x.note}` : ""}</small>
        </div>
      ))}
    </div>
  );
}

export default function Projects() {
  const items = useItems("project");
  const c = useC();
  return (
    <Shelf
      id="projects"
      items={items}
      theme="dark"
      actions={(it, _close, ver) => (
        <>
          {!it.demo && (isApp(it.tag) ? <Downloads it={it} ver={ver} /> : it.url && <a className="dbtn" href={it.url} target="_blank" rel="noopener noreferrer">{c.visit}</a>)}
          <Engage it={it} />
        </>
      )}
    />
  );
}
