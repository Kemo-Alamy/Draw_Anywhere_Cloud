"use client";
import { useEffect, useState } from "react";

export type AboutPanel = { l1?: string; l2?: string; p?: string };
export type SiteCfg = { socials: Record<string, string>; about: { ar?: AboutPanel[]; en?: AboutPanel[] } };

let cache: Promise<SiteCfg> | null = null;
const load = () =>
  (cache ??= fetch("/api/config")
    .then((r) => r.json())
    .then((d) => ({ socials: d.socials || {}, about: d.about || {} }))
    .catch(() => ({ socials: {}, about: {} })));

/** Public settings edited from the dashboard (social links, About text). Fetched once per page load. */
export function useSiteConfig(): SiteCfg {
  const [cfg, setCfg] = useState<SiteCfg>({ socials: {}, about: {} });
  useEffect(() => { load().then(setCfg); }, []);
  return cfg;
}
