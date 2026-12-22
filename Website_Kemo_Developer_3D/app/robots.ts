import type { MetadataRoute } from "next";
import { SITE } from "@/lib/site";

export default function robots(): MetadataRoute.Robots {
  return { rules: [{ userAgent: "*", allow: ["/", "/api/items", "/api/config", "/api/stats"], disallow: ["/api/", "/signin", "/forgot", "/orders"] }], sitemap: `${SITE}/sitemap.xml`, host: SITE };
}
