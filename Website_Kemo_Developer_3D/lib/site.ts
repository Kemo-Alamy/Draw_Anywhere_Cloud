/** Public address of the site. Set NEXT_PUBLIC_SITE_URL in Vercel when a custom domain is added. */
export const SITE = (process.env.NEXT_PUBLIC_SITE_URL || "https://website-kemo-developer-3d.vercel.app").replace(/\/$/, "");
