# Dependency & Framework Compatibility Report

## Website Dependency Vulnerability Audit (`website/`)
Command executed: `npm --prefix website audit --omit=dev`  
Result: **`found 0 vulnerabilities`**

## Framework Matrix (`website/package.json`)
| Package | Version | Notes |
|---|---|---|
| `react` / `react-dom` | `^18.3.1` | Stable React 18 pairing |
| `vite` | `^6.1.0` (resolved `6.4.6`) | Production build passed in 7.68s |
| `typescript` | `^5.7.3` | `tsc -b` strict mode passed |
| `tailwindcss` | `^3.4.17` | Single design-token palette in `tailwind.config.js` |
| `@supabase/supabase-js` | `^2.49.1` | Public anon client only when env vars exist |
| `@tanstack/react-query` | `^5.66.0` | Remote server state |
| `zustand` | `^5.0.3` | Local cart state (server remains authoritative on checkout) |
| `gsap` | `^3.15.1` | Scoped to Food Studio stage construction timeline only |
| `framer-motion` | `^15.0.3` | UI transitions wrapped in `<MotionConfig reducedMotion="user">` |
| `@formkit/auto-animate` | `^0.11.0` | Lightweight list transitions |
| `lucide-react` | `^0.475.0` | Icons |

## Conflict Notes
- **Not installed (no conflict):** `lenis`, `three`, `@react-three/fiber`, `shadcn/ui`, `react-bits`, `magic-ui`, `aceternity`.
- **Bundle size notice (Informational):** Vite reported `index-*.js` is `1,237.87 kB` minified (`339.94 kB` gzip). Consider lazy-loading `/erp` and `/studio` routes in a future optimization pass.
- **No uncontrolled dependency upgrades were performed.**
