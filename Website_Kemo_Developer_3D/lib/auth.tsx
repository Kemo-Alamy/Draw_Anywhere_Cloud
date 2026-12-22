"use client";
import { createContext, ReactNode, useContext, useEffect, useState } from "react";
import { onAuthStateChanged, signOut, User } from "firebase/auth";
import { auth } from "./firebase";

type Ctx = { user: User | null; ready: boolean; logout: () => Promise<void>; name: string; refresh: () => Promise<void> };
const A = createContext<Ctx>({ user: null, ready: false, logout: async () => {}, name: "", refresh: async () => {} });

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null);
  const [ready, setReady] = useState(false);
  const [, bump] = useState(0);
  useEffect(
    () =>
      onAuthStateChanged(auth, (u) => {
        setUser(u);
        setReady(true);
      }),
    []
  );
  const refresh = async () => {
    try { await auth.currentUser?.reload(); await auth.currentUser?.getIdToken(true); } catch {}
    bump((n) => n + 1);
  };
  const name = (user?.displayName || user?.email?.split("@")[0] || "").trim();
  return <A.Provider value={{ user, ready, logout: () => signOut(auth), name, refresh }}>{children}</A.Provider>;
}
export const useAuth = () => useContext(A);
