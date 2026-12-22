"use client";
import { useCallback, useEffect, useState } from "react";

export type Line = { id: string; title: string; price: number; qty: number };
const KEY = "kemo_cart";
const EV = "kemo-cart";

const read = (): Line[] => {
  try {
    const v = JSON.parse(localStorage.getItem(KEY) || "[]");
    return Array.isArray(v) ? v.filter((l) => l && typeof l.id === "string" && l.qty > 0) : [];
  } catch {
    return [];
  }
};
const write = (l: Line[]) => {
  try { localStorage.setItem(KEY, JSON.stringify(l)); } catch {}
  window.dispatchEvent(new Event(EV));
};

/** Cart lives in localStorage only (no server). */
export function useCart() {
  const [lines, setLines] = useState<Line[]>([]);
  useEffect(() => {
    const sync = () => setLines(read());
    sync();
    window.addEventListener(EV, sync);
    window.addEventListener("storage", sync);
    return () => { window.removeEventListener(EV, sync); window.removeEventListener("storage", sync); };
  }, []);
  const add = useCallback((l: Omit<Line, "qty">) => {
    const cur = read();
    const f = cur.find((x) => x.id === l.id);
    if (f) f.qty = Math.min(f.qty + 1, 99); else cur.push({ ...l, qty: 1 });
    write(cur);
  }, []);
  const remove = useCallback((id: string) => write(read().filter((x) => x.id !== id)), []);
  const clear = useCallback(() => write([]), []);
  const count = lines.reduce((a, l) => a + l.qty, 0);
  const total = lines.reduce((a, l) => a + l.qty * l.price, 0);
  return { lines, add, remove, clear, count, total };
}

export const waLink = (text: string) =>
  `https://wa.me/${process.env.NEXT_PUBLIC_WHATSAPP_NUMBER || "201115168017"}?text=${encodeURIComponent(text)}`;
