# Event Booking: Frontend

Next.js frontend for the Event Booking platform. It is a **Backend-for-Frontend (BFF)**: the browser
only ever talks to this Next.js server, which holds the JWTs in httpOnly cookies and calls the Spring API.

> Architecture, auth design and the API are documented in the [root README](../README.md#frontend).
> This file is the developer guide for working inside `frontend/`.

**Stack:** Next.js 16 (App Router, Cache Components, React 19), TypeScript, Tailwind CSS 4,
shadcn/ui on Base UI, react-hook-form + zod, `openapi-typescript` + `openapi-fetch`, pnpm.

---

## Quick start

Requirements: Node 26 (pinned in [`../.node-version`](../.node-version), picked up by fnm/nvm) and
pnpm (version pinned in `package.json` → `packageManager`). The backend must be running on port 8080
(see the [root README](../README.md#getting-started)).

```bash
cp .env.example .env.local      # API_BASE_URL=http://localhost:8080
pnpm install
pnpm dev                        # http://localhost:3000
```

Log in with the admin you created in the backend setup, or register a new account at `/register`.

## Scripts

| Script | What it does |
|---|---|
| `pnpm dev` | dev server on http://localhost:3000 |
| `pnpm build` | production build (also type-checks) |
| `pnpm start` | serve the production build |
| `pnpm lint` | ESLint |
| `pnpm typecheck` | `next typegen` (generates `next-env.d.ts` and route types like `PageProps`), then `tsc --noEmit` |
| `pnpm api:types` | regenerate `src/lib/api/schema.d.ts` from the **running** backend's `/v3/api-docs` |

CI ([`frontend-ci.yml`](../.github/workflows/frontend-ci.yml)) runs `lint`, `typecheck` and `build`
on every pull request. Run them locally before pushing.

## Environment variables

| Variable | Where | Purpose |
|---|---|---|
| `API_BASE_URL` | server only | Base URL of the Spring API. Required: `src/lib/api/client.ts` throws at import if it's missing. |

It deliberately has **no** `NEXT_PUBLIC_` prefix: the browser never needs (or learns) the API address.

## Project structure

```
src/
├── proxy.ts                      runs before every request: token refresh, route protection
├── app/
│   ├── layout.tsx                root layout: font, <Toaster />
│   ├── page.tsx                  "/" → redirects to /profile
│   ├── (auth)/                   centered-card layout, anonymous users only
│   │   ├── login/                page + login-form (client)
│   │   └── register/             page + register-form (client)
│   ├── (app)/                    layout with header + user menu, logged-in users
│   │   ├── profile/
│   │   └── admin/users/          list (filters in the URL) and [id] details + actions
│   ├── auth/session-expired/     route handler: clears a session Spring rejected
│   └── actions/                  server actions: auth.ts, admin.ts
├── components/
│   ├── ui/                       shadcn/ui components (generated, Base UI based)
│   ├── layout/                   site header, user menu
│   └── admin/                    admin-only building blocks
└── lib/
    ├── api/                      typed client, generated schema.d.ts, Problem Details → form errors
    ├── auth/                     cookies, session, getCurrentUser, JWT claim reading
    ├── validation/               zod schemas shared by forms and server actions
    └── format.ts                 date formatting
```

Folders in parentheses are **route groups**: they share a layout but are not part of the URL
(`(app)/profile` is served at `/profile`).

## How to…

### Call the backend

Only from server code (server components, server actions, route handlers). `@/lib/api/client`
imports `server-only`, so importing it from a client component fails the build.

```ts
import { api } from "@/lib/api/client";
import { authHeaders } from "@/lib/auth/session";

const { data, error, response } = await api.GET("/api/users/{id}", {
    params: { path: { id } },
    headers: await authHeaders(),   // forwards the user's own access token
});
```

Paths, parameters and response types all come from `schema.d.ts`, so a typo or a backend DTO change is
a compile error. For the logged-in user, use `getCurrentUser()` / `requireUser()` from
`@/lib/auth/current-user`: they are cached per request, so header and page share one API call.

### Pick up a backend API change

1. Start the backend.
2. `pnpm api:types`
3. `pnpm typecheck` shows every place that needs updating.
4. Commit `schema.d.ts` together with the change (CI type-checks against it without a backend).

### Add a page

- Put it in `(app)/` for logged-in pages (gets the header) or `(auth)/` for login-style pages.
- The proxy protects every route except `/login` and `/register` by default; `/admin/**` also needs
  the `ADMIN` role.
- Type props with the generated helpers: `PageProps<"/admin/users/[id]">`, `LayoutProps<"/">`
  (route groups are left out of the route literal).
- **Cache Components:** anything that reads cookies, headers or search params is dynamic and must
  render inside `<Suspense>`. Put the static shell (title, layout) outside, and the data-reading
  component inside with a skeleton fallback. `pnpm build` fails if you forget.

### Add a form

Follow `(auth)/register/`:

1. A zod schema in `lib/validation/` mirroring the Java DTO's Bean Validation rules.
2. A client form using `react-hook-form` + `zodResolver(schema)` and the shadcn `Field` components.
3. A server action that **parses the same schema again** and maps Spring's Problem Details with
   `toActionError()`; the form puts `fieldErrors` on the matching inputs with `setError`.

### Write a server action

Every exported function in a `"use server"` file is a **public POST endpoint**, callable with any
payload. So:

- validate every argument (zod), even if the form already did;
- don't check permissions in the action: forward the caller's token with `authHeaders()` and let
  Spring answer 401/403;
- keep helpers that shouldn't be callable **unexported**;
- call `redirect()` outside `try/catch` (it works by throwing);
- after a mutation, `revalidatePath()` the pages that show the changed data.

### Use shadcn/ui components

Add new ones with `pnpm dlx shadcn@latest add <component>`. This setup is based on **Base UI**, not
Radix: use the `render` prop where older examples use `asChild`, e.g.
`<DropdownMenuTrigger render={<Button variant="ghost" />}>`. For menu links use
`DropdownMenuLinkItem render={<Link href="…" />}`.

## Things that are easy to get wrong

- **This is Next.js 16.** Middleware is `src/proxy.ts` (exported `proxy` function), request APIs such as
  `cookies()`, `headers()`, `params` and `searchParams` are async, and Cache Components is on. When in
  doubt, check the docs bundled in `node_modules/next/dist/docs/` rather than older tutorials
  (see [`AGENTS.md`](AGENTS.md)).
- **Server components can't set or delete cookies.** Only server actions, route handlers and the proxy
  can. That's why a rejected session goes through `/auth/session-expired` instead of straight to `/login`
  (which would loop with the proxy).
- **The proxy's role check is UX only.** It reads the JWT without verifying the signature; Spring is
  the authority on every call.
- **`next` redirect targets** must stay relative paths (`safeNext()` in `actions/auth.ts`) to avoid open
  redirects.
- **Stale type errors** mentioning `.next/dev/types` after moving or deleting a route: run
  `pnpm typecheck` (its `next typegen` step clears them) or restart `pnpm dev`.
