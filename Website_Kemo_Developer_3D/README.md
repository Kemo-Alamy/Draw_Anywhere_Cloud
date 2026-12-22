# KEMO DEVELOPER — Website_Kemo_Developer_3D

Next.js 15 · Tailwind 4 · raw WebGL particle wave · Firebase (Auth + Firestore) · Cloudinary · EmailJS (OTP) · Vercel

Home → Projects → Store → About → Contact → Footer. AR/EN toggle, likes/comments, /stats, /comments, hidden admin dashboard.
No video and no 3D character files are needed.

## Deploy
1. Push this folder to your GitHub repo `Website_Kemo_Developer_3D` (the `.env*` files are git-ignored). Vercel redeploys automatically.
2. Vercel → Settings → Environment Variables: copy everything from `.env.example` and fill the SECRET ones:
   - `FIREBASE_CLIENT_EMAIL`, `FIREBASE_PRIVATE_KEY` — from the Firebase service-account JSON (paste the key including the BEGIN/END lines)
   - `EMAILJS_PRIVATE_KEY` — EmailJS → Account → API keys (enable "Allow EmailJS API for non-browser applications"; template "To Email" = `{{email}}`)
   - `OTP_SECRET` — any long random string
   - `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET` — Cloudinary → Settings → API keys (admin uploads are server-signed)
3. Firebase console → Firestore → Rules → paste `firestore.rules` → Publish (deny-all is correct: all data goes through the server).
4. Firebase console → Authentication → Settings → Authorized domains → add your `*.vercel.app` domain.
5. Redeploy, create + verify an account with the admin email, open the eye icon in the footer and set the secret admin code.

Local run: `cp .env.example .env.local`, fill the secrets, `npm i`, `npm run dev`.
