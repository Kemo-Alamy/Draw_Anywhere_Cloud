import type { Metadata, Viewport } from "next";
import "./globals.css";
import Header from "@/components/Header";
import SmoothScroll from "@/components/SmoothScroll";
import { I18nProvider } from "@/lib/i18n";
import { AuthProvider } from "@/lib/auth";
import { SITE } from "@/lib/site";

export const metadata: Metadata = {
  metadataBase: new URL(SITE),
  manifest: "/manifest.webmanifest",
  title: { default: "KEMO DEVELOPER", template: "%s | KEMO DEVELOPER" },
  applicationName: "KEMO DEVELOPER",
  description: "KEMO DEVELOPER — موقع كريم عمار: مشاريع برمجية ومتجر منتجات بتجربة ثلاثية الأبعاد سريعة وآمنة. 3D portfolio, projects and store by Kareem Ammar.",
  keywords: ["KEMO DEVELOPER", "Kemo Developer", "كريم عمار", "Kareem Ammar", "مطور مواقع", "web developer", "3D portfolio"],
  authors: [{ name: "Kareem Ammar" }],
  alternates: { canonical: "/" },
  robots: { index: true, follow: true },
  icons: {
    icon: [{ url: "/favicon.ico", sizes: "48x48" }, { url: "/icon.png", type: "image/png", sizes: "512x512" }],
    apple: [{ url: "/apple-icon.png", sizes: "180x180" }],
  },
  appleWebApp: { title: "KEMO DEVELOPER", capable: true },
  openGraph: { title: "KEMO DEVELOPER", siteName: "KEMO DEVELOPER", description: "3D portfolio, projects and store by Kareem Ammar.", type: "website", url: "/", images: [{ url: "/icon-512.png", width: 512, height: 512, alt: "KEMO DEVELOPER" }] },
  twitter: { card: "summary", title: "KEMO DEVELOPER", images: ["/icon-512.png"] },
};
export const viewport: Viewport = { themeColor: "#150c07", width: "device-width", initialScale: 1 };

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="ar" dir="rtl">
      <body>
        <script
          type="application/ld+json"
          dangerouslySetInnerHTML={{
            __html: JSON.stringify({
              "@context": "https://schema.org",
              "@type": "WebSite",
              name: "KEMO DEVELOPER",
              alternateName: ["Kemo Developer", "كيمو ديفيلوبر"],
              url: SITE + "/",
              inLanguage: ["ar", "en"],
              publisher: { "@type": "Person", name: "Kareem Ammar", alternateName: "كريم عمار" },
            }),
          }}
        />
        <I18nProvider>
          <AuthProvider>
            <SmoothScroll />
            <div className="grain" aria-hidden="true" />
            <Header />
            {children}
          </AuthProvider>
        </I18nProvider>
      </body>
    </html>
  );
}
