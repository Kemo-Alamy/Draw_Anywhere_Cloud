import type { MetadataRoute } from "next";
import { SITE } from "@/lib/site";

export default function sitemap(): MetadataRoute.Sitemap {
  const now = new Date();
  return ["", "/stats", "/comments"].map((p) => ({ url: SITE + p, lastModified: now, changeFrequency: "weekly", priority: p ? 0.5 : 1 }));
}
