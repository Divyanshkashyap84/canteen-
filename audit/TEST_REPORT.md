# Test Verification Report — SU Smart Canteen

## Executed Automated Checks (Real Execution Evidence)

| Test Suite | Command | Result | Details |
|---|---|---|---|
| **Security & conflict API checks** | `node website/scripts/runAuditTests.mjs` | **PASS (11/11)** | Unconfigured `503` honesty checks, unauthenticated `/api/orders` → `401`, forged webhook HMAC → `401`, COD checkout rejection → `400`, random-salted `scrypt` PIN hashing, rate limiter `429` + `Retry-After`, log redaction, malformed tracking query → `400`, all 12 required error codes verified |
| **Website dependency audit** | `npm --prefix website audit --omit=dev` | **PASS** | `found 0 vulnerabilities` |
| **Website TypeScript + Vite build** | `npm --prefix website run build` | **PASS** | `tsc -b && vite build` exited `0` in `7.68s` |
| **Android build & unit tests** | `compile_applet` + `./gradlew :app:testDebugUnitTest --console=plain` | **PASS** | Compiled and passed prior to docs-only audit turn |
| **Master menu seed count** | `grep` + `migrateToSupabase.mjs --dry-run` | **PASS** | 14 categories, 77 confirmed dishes, 84 priced options, 7 pickup slots, 6 HSN/SAC, 19 GL accounts |

## Pending External Tests (Cannot Execute Without Live Cloud/Gateway)
- Live Supabase RLS penetration test & multi-tenant isolation query test
- Live PostgreSQL concurrent last-slot / last-inventory / duplicate-invoice race tests
- Live UPI payment gateway sandbox webhook replay & recovery test
- End-to-end Vercel HTTPS + Android APK live sync & airplane-mode test
- Physical Android WebView / mobile browser UPI deep-link test
