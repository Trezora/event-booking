export const ACCESS_COOKIE = "eb_access";
export const REFRESH_COOKIE = "eb_refresh";

const REFRESH_MAX_AGE = 60 * 60 * 24 * 7;

const base = {
    httpOnly: true,
    secure: process.env.NODE_ENV === "production",
    sameSite: "lax" as const,
    path: "/",
};

export function accessCookie(token: string, expiresIn: number) {
    return { name: ACCESS_COOKIE, value: token, ...base, maxAge: Math.max(expiresIn - 30, 0) };
}

export function refreshCookie(token: string) {
    return { name: REFRESH_COOKIE, value: token, ...base, maxAge: REFRESH_MAX_AGE };
}