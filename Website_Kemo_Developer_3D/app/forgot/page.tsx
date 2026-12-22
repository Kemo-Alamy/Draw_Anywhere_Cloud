"use client";
import { useState } from "react";
import Link from "next/link";
import { post } from "@/lib/api";
import { useI18n, Key } from "@/lib/i18n";
import AuthShell from "@/components/AuthShell";

type Step = "ask" | "code" | "done";
const emailOk = (s: string) => /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(s);

export default function Page() {
  const { t } = useI18n();
  const [step, setStep] = useState<Step>("ask");
  const [name, setName] = useState("");
  const [email, setEmail] = useState("");
  const [code, setCode] = useState("");
  const [password, setPassword] = useState("");
  const [busy, setBusy] = useState(false);
  const [msg, setMsg] = useState<Key>("laraForgot");

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (busy) return;
    if (step === "ask") {
      if (name.trim().length < 2) return setMsg("laraNoName");
      if (!emailOk(email.trim())) return setMsg("laraBadEmail");
    } else if (step === "code" && password.length < 8) return setMsg("laraShortPass");
    setBusy(true);
    try {
      if (step === "ask") {
        const r = await post("/api/auth/forgot/request", { name, email });
        if (r.ok) { setStep("code"); setMsg("laraOtp"); }
        else setMsg(r.status === 429 ? "laraBusy" : r.data?.error === "mismatch" ? "laraNameMismatch" : "laraErr");
      } else if (step === "code") {
        const r = await post("/api/auth/forgot/reset", { email, code, password });
        if (r.ok) { setStep("done"); setMsg("laraDone"); }
        else setMsg(r.status === 429 ? "laraBusy" : r.data?.error === "code" ? "laraBadCode" : "laraErr");
      }
    } finally { setBusy(false); }
  };

  return (
    <AuthShell bubble={t(msg)}>
      <h1 className="title-grad text-center text-3xl font-black">{t("forgot")}</h1>
      {step === "done" ? (
        <Link href="/signin" className="btn-primary mt-8 block w-full rounded-2xl py-4 text-center text-lg font-bold text-white">{t("signIn")}</Link>
      ) : (
        <form onSubmit={submit} className="mt-7 space-y-4" noValidate>
          {step === "ask" ? (
            <>
              <input className="input" placeholder={t("name")} aria-label={t("name")} maxLength={40} value={name} onChange={(e) => setName(e.target.value)} />
              <input className="input" dir="ltr" type="email" placeholder={t("email")} aria-label={t("email")} value={email} onChange={(e) => setEmail(e.target.value)} />
            </>
          ) : (
            <>
              <p className="text-center text-sm text-[#ead9c0]/80">{t("otpSent")}</p>
              <input className="input text-center text-3xl font-bold tracking-[.5em]" dir="ltr" inputMode="numeric" maxLength={6} placeholder="••••••"
                aria-label={t("code")} value={code} onChange={(e) => setCode(e.target.value.replace(/\D/g, ""))} autoFocus />
              <input className="input" dir="ltr" type="password" placeholder={t("newPassword")} aria-label={t("newPassword")} autoComplete="new-password"
                value={password} onChange={(e) => setPassword(e.target.value)} />
            </>
          )}
          <button disabled={busy} className="btn-primary w-full rounded-2xl py-4 text-lg font-bold text-white disabled:opacity-60">
            {busy ? "..." : step === "ask" ? t("send") : t("reset")}
          </button>
        </form>
      )}
    </AuthShell>
  );
}
