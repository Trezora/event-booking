import { NextResponse, type NextRequest } from "next/server";
import { ACCESS_COOKIE, REFRESH_COOKIE, accessCookie, refreshCookie } from "@/lib/auth/cookies";

type Tokens = { accessToken: string; refreshToken: string; expiresIn: number };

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

export async function proxy(request: NextRequest) {
    const access = request.cookies.get(ACCESS_COOKIE)?.value;
    const refreshToken = request.cookies.get(REFRESH_COOKIE)?.value;

    if (access || !refreshToken) {
        return NextResponse.next();
    }

    const tokens = await refreshOnce(refreshToken, request.headers.get("user-agent") ?? "unknown");

    if (!tokens) {
        request.cookies.delete(REFRESH_COOKIE);
        const response = NextResponse.next({ request });
        response.cookies.delete(REFRESH_COOKIE);
        return response;
    }

    request.cookies.set(ACCESS_COOKIE, tokens.accessToken);
    request.cookies.set(REFRESH_COOKIE, tokens.refreshToken);
    const response = NextResponse.next({ request });

    response.cookies.set(accessCookie(tokens.accessToken, tokens.expiresIn));
    response.cookies.set(refreshCookie(tokens.refreshToken));
    return response;
}

export const config = {
    matcher: ["/((?!_next/static|_next/image|favicon.ico|.*\\.(?:svg|png|jpg|jpeg|gif|webp)$).*)"],
};