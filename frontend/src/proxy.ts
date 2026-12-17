import { NextResponse, type NextRequest } from "next/server";
import { ACCESS_COOKIE, REFRESH_COOKIE, accessCookie, refreshCookie } from "@/lib/auth/cookies";

type Tokens = { accessToken: string; refreshToken: string; expiresIn: number };

const PUBLIC_PATHS = ["/login", "/register"];

const inflight = new Map<string, Promise<Tokens | null>>();

async function callRefresh(refreshToken: string, userAgent: string): Promise<Tokens | null> {
    const res = await fetch(`${process.env.API_BASE_URL}/api/auth/refresh`, {
        method: "POST",
        headers: { "Content-Type": "application/json", "User-Agent": userAgent },
        body: JSON.stringify({ refreshToken }),
        cache: "no-store",
    });
    return res.ok ? res.json() : null;
}

function refreshOnce(refreshToken: string, userAgent: string) {
    let pending = inflight.get(refreshToken);
    if (!pending) {
        pending = callRefresh(refreshToken, userAgent)
            .catch(() => null)
            .finally(() => setTimeout(() => inflight.delete(refreshToken), 10_000));
        inflight.set(refreshToken, pending);
    }
    return pending;
}

// ---------- helpers ----------

function isPublic(pathname: string) {
    return PUBLIC_PATHS.some((p) => pathname === p || pathname.startsWith(`${p}/`));
}

// reads the roles claim WITHOUT verifying the signature: only for routing decisions (see above)
function rolesFrom(accessToken: string): string[] {
    try {
        const payload = accessToken.split(".")[1].replace(/-/g, "+").replace(/_/g, "/");
        const claims = JSON.parse(atob(payload));
        return Array.isArray(claims.roles) ? claims.roles : [];
    } catch {
        return [];
    }
}

// a redirect must also carry cookies that were refreshed/cleared in this same request
function redirectTo(url: URL, carry: NextResponse | null) {
    const redirect = NextResponse.redirect(url);
    carry?.cookies.getAll().forEach((cookie) => redirect.cookies.set(cookie));
    return redirect;
}

// ---------- proxy ----------

export async function proxy(request: NextRequest) {
    const { pathname, search } = request.nextUrl;

    let accessToken = request.cookies.get(ACCESS_COOKIE)?.value;
    const refreshToken = request.cookies.get(REFRESH_COOKIE)?.value;
    let response: NextResponse | null = null; // holds cookie changes from a refresh

    // 1) access cookie expired but refresh token present → refresh
    if (!accessToken && refreshToken) {
        const tokens = await refreshOnce(refreshToken, request.headers.get("user-agent") ?? "unknown");

        if (tokens) {
            request.cookies.set(ACCESS_COOKIE, tokens.accessToken);
            request.cookies.set(REFRESH_COOKIE, tokens.refreshToken);
            response = NextResponse.next({ request });
            response.cookies.set(accessCookie(tokens.accessToken, tokens.expiresIn));
            response.cookies.set(refreshCookie(tokens.refreshToken));
            accessToken = tokens.accessToken;
        } else {
            request.cookies.delete(REFRESH_COOKIE);
            response = NextResponse.next({ request });
            response.cookies.delete(REFRESH_COOKIE);
        }
    }

    const loggedIn = Boolean(accessToken);

    // 2) anonymous user on a protected page → login, remember where they wanted to go
    if (!loggedIn && !isPublic(pathname)) {
        const url = new URL("/login", request.url);
        url.searchParams.set("next", pathname + search);
        return redirectTo(url, response);
    }

    // 3) logged-in user on login/register → profile
    if (loggedIn && isPublic(pathname)) {
        return redirectTo(new URL("/profile", request.url), response);
    }

    // 4) admin area needs the ADMIN role
    if (pathname.startsWith("/admin") && !rolesFrom(accessToken!).includes("ADMIN")) {
        return redirectTo(new URL("/profile", request.url), response);
    }

    return response ?? NextResponse.next();
}

export const config = {
    matcher: ["/((?!_next/static|_next/image|favicon.ico|.*\\.(?:svg|png|jpg|jpeg|gif|webp)$).*)"],
};