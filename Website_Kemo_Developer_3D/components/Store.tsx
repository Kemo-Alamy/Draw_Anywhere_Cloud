"use client";
import { useState } from "react";
import Shelf from "./Shelf";
import { useItems, Item } from "@/lib/items";
import { useC } from "@/lib/content";
import { useCart } from "@/lib/cart";
import { useCheckout } from "@/lib/checkout";

function CartPill() {
  const c = useC();
  const cart = useCart();
  const [open, setOpen] = useState(false);
  const co = useCheckout();
  return (
    <div className="cart">
      <button className="cart-btn" onClick={() => setOpen((v) => !v)} aria-expanded={open} aria-label={c.cart}>
        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round"><path d="M3 4h2l2.4 11h10.2L20 7H6.200" /><circle cx="9" cy="19.500" r="1.400" /><circle cx="17" cy="19.500" r="1.400" /></svg>
        {cart.count > 0 && <b>{cart.count}</b>}
      </button>
      {open && (
        <div className="cart-pop">
          {cart.lines.length === 0 ? (
            <p>{c.cartEmpty}</p>
          ) : (
            <>
              {cart.lines.map((l) => (
                <div key={l.id} className="cart-line">
                  <span>{l.title} × {l.qty}</span>
                  <span>{l.price * l.qty} {c.cur}</span>
                  <button onClick={() => cart.remove(l.id)} aria-label="remove">×</button>
                </div>
              ))}
              <div className="cart-total"><span>{c.total}</span><b>{cart.total} {c.cur}</b></div>
              {co.err && <p className="cart-err">{co.err}</p>}
              <button className="dbtn solid" disabled={co.busy} onClick={() => co.go(cart.lines, true)}>{co.busy ? "..." : c.orderAll}</button>
            </>
          )}
        </div>
      )}
    </div>
  );
}

function Actions({ it }: { it: Item }) {
  const c = useC();
  const cart = useCart();
  const co = useCheckout();
  const [added, setAdded] = useState(false);
  if (it.price == null) return null;
  return (
    <>
      <div className="dprice">{it.price} {c.cur}</div>
      <button className="dbtn solid" onClick={() => { cart.add({ id: it.id, title: it.title, price: it.price! }); setAdded(true); setTimeout(() => setAdded(false), 1800); }}>
        {added ? c.inCart : c.addCart}
      </button>
      <button className="dbtn" disabled={co.busy} onClick={() => co.go([{ id: it.id, title: it.title, price: it.price!, qty: 1 }], false)}>{co.busy ? "..." : c.orderOne}</button>
      {co.err && <p className="cart-err">{co.err}</p>}
    </>
  );
}

export default function Store() {
  const items = useItems("product");
  return <Shelf id="store" items={items} theme="light" topSlot={<CartPill />} actions={(it) => <Actions it={it} />} />;
}
