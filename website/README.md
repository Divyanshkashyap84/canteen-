# Smart Canteen — Customer Website (`/website`)

Independent public customer ordering website for **Swaminarayan University Smart Canteen**.
Not bundled into the Android admin APK.

## Vercel Deployment Settings
- **Root Directory:** `website`
- **Framework Preset:** `Vite`
- **Install Command:** `npm install`
- **Build Command:** `npm run build`
- **Output Directory:** `dist`

## Environment Variables (Client-Safe Only)
- `VITE_SUPABASE_URL`
- `VITE_SUPABASE_ANON_KEY`
- `VITE_API_BASE_URL` (your deployed HTTPS backend API)
- `VITE_REAL_PAYMENTS_ENABLED=false` (keep `false` until authorized merchant approval)

Never add `SUPABASE_SERVICE_ROLE_KEY` or payment secrets to this frontend project.
