"use client";
import Link from "next/link";
import { ReactNode } from "react";
import { useI18n } from "@/lib/i18n";

/** Glass card used by the sign-in / forgot-password pages. */
export default function AuthShell({ children, bubble }: { children: ReactNode; bubble?: string }) {
  const { t } = useI18n();
  return (
    <main className="auth-bg relative z-30 grid min-h-screen place-items-center justify-items-center px-4 py-28">
      <div className="relative w-full max-w-md">
        <div className="glass relative rounded-[28px] p-7 sm:p-9">
          {children}
          {bubble ? <p className="auth-msg" role="status" aria-live="polite">{bubble}</p> : null}
        </div>
        <Link href="/" className="mt-5 block text-center text-sm text-[#e0c9a8]/70 hover:text-white">← {t("home")}</Link>
      </div>
    </main>
  );
}
