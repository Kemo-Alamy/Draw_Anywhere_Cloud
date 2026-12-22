"use client";
import { Suspense, useState } from "react";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { signInWithEmailAndPassword, signOut } from "firebase/auth";
import { doc, getDoc } from "firebase/firestore";
import { auth, db } from "@/lib/firebase";
import { post } from "@/lib/api";
import { useI18n, Key } from "@/lib/i18n";
import AuthShell from "@/components/AuthShell";

type Step = "signin" | "signup" | "otp";
const emailOk = (s: string) => /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(s);

function Form() {
  const { t } = useI18n();
  const router = useRouter();
  const qs = useSearchParams();
  const [step, setStep] = useState<Step>(qs.get("mode") === "signup" ? "signup" : "signin");
  const [name, setName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [code, setCode] = useState("");
  const [busy, setBusy] = useState(false);
  const [msg, setMsg] = useState<Key>(step === "signup" ? "laraSignUp" : "laraSignIn");
  const say_ = (k: Key) => setMsg(k);

  const finish = async () => {
    const cred = await signInWithEmailAndPassword(auth, email.trim(), password);
    const token = await cred.user.getIdToken();
    const w = await post<{ name: string; isNew: boolean }>("/api/auth/welcome", {}, token);
    if (w.ok) {
      try { sessionStorage.setItem("kemo_welcome", JSON.stringify({ name: w.data.name, isNew: w.data.isNew })); } catch {}
      router.push("/");
    } else throw new Error("welcome");
  };

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (busy) return;
    if (step === "signup" && name.trim().length < 2) return say_("laraNoName");
    if (!emailOk(email.trim())) return say_("laraBadEmail");
    if (step !== "otp" && password.length < 8) return say_("laraShortPass");
    setBusy(true);
    try {
      if (step === "signup") {
        const r = await post("/api/auth/signup", { name, email, password });
        if (r.ok) { setStep("otp"); say_("laraOtp"); }
        else if (r.status === 502) { setStep("otp"); say_("mailFail"); }
        else say_(r.status === 409 ? "laraExists" : r.status === 429 ? "laraBusy" : r.data?.error === "password" ? "laraShortPass" : "laraErr");
      } else if (step === "signin") {
        let verified = false;
        try {
          const cred = await signInWithEmailAndPassword(auth, email.trim(), password);
          const snap = await getDoc(doc(db, "users", cred.user.uid));
          verified = snap.exists() && snap.data().verified === true;
          await signOut(auth);
        } catch { say_("laraWrongLogin"); return; }
        if (verified) { await finish(); }
        else { const o = await post("/api/auth/otp/send", { email }); setStep("otp"); say_(o.ok ? "laraOtp" : o.status === 502 ? "mailFail" : "laraErr"); }
      } else {
        const r = await post("/api/auth/otp/verify", { email, code });
        if (r.ok) { say_("laraGood"); await finish(); }
        else say_(r.status === 429 ? "laraBusy" : "laraBadCode");
      }
    } catch { say_("laraErr"); }
    finally { setBusy(false); }
  };

  const resend = async () => { const o = await post("/api/auth/otp/send", { email }); say_(o.ok ? "laraOtp" : o.status === 502 ? "mailFail" : "laraBusy"); };

  return (
    <AuthShell bubble={t(msg)}>
      <h1 className="title-grad text-center text-3xl font-black">{step === "signup" ? t("signUp") : step === "otp" ? t("verify") : t("signIn")}</h1>
      <form onSubmit={submit} className="mt-7 space-y-4" noValidate>
        {step === "otp" ? (
          <>
            <p className="text-center text-sm text-[#ead9c0]/80">{t("otpSent")}<br /><span dir="ltr" className="font-semibold text-white">{email}</span></p>
            <input className="input text-center text-3xl font-bold tracking-[.5em]" dir="ltr" inputMode="numeric" autoComplete="one-time-code"
              maxLength={6} placeholder="••••••" value={code} onChange={(e) => setCode(e.target.value.replace(/\D/g, ""))} aria-label={t("code")} autoFocus />
            <button type="button" onClick={resend} className="w-full text-center text-sm text-[#e0c9a8]/80 hover:text-white">{t("resend")}</button>
          </>
        ) : (
          <>
            {step === "signup" && (
              <input className="input" placeholder={t("name")} aria-label={t("name")} autoComplete="name" maxLength={40} value={name} onChange={(e) => setName(e.target.value)} />
            )}
            <input className="input" dir="ltr" type="email" placeholder={t("email")} aria-label={t("email")} autoComplete="email" value={email} onChange={(e) => setEmail(e.target.value)} />
            <input className="input" dir="ltr" type="password" placeholder={t("password")} aria-label={t("password")}
              autoComplete={step === "signup" ? "new-password" : "current-password"} value={password} onChange={(e) => setPassword(e.target.value)} />
          </>
        )}
        <button disabled={busy} className="btn-primary w-full rounded-2xl py-4 text-lg font-bold text-white disabled:opacity-60">
          {busy ? "..." : step === "signup" ? t("signUp") : step === "otp" ? t("verify") : t("signIn")}
        </button>
      </form>
      {step === "signin" && (
        <div className="mt-5 flex items-center justify-between text-sm">
          <Link href="/forgot" className="text-[#e0c9a8]/80 hover:text-white">{t("forgot")}</Link>
          <button onClick={() => { setStep("signup"); say_("laraSignUp"); }} className="text-[#e0c9a8]/80 hover:text-white">{t("noAccount")} <b>{t("signUp")}</b></button>
        </div>
      )}
      {step === "signup" && (
        <div className="mt-5 text-center text-sm">
          <button onClick={() => { setStep("signin"); say_("laraSignIn"); }} className="text-[#e0c9a8]/80 hover:text-white">{t("haveAccount")} <b>{t("signIn")}</b></button>
        </div>
      )}
    </AuthShell>
  );
}
export default function Page() { return <Suspense><Form /></Suspense>; }
