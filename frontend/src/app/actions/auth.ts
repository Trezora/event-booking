"use server";

// Every exported function in a "use server" file is a public POST endpoint:
// anyone can call it with any payload, so input is validated again here (like @Valid in Spring).

import { cookies, headers } from "next/headers";
import { redirect } from "next/navigation";
import { z } from "zod";
import { api } from "@/lib/api/client";
import { ACCESS_COOKIE, REFRESH_COOKIE, accessCookie, refreshCookie } from "@/lib/auth/cookies";
import { rolesFrom } from "@/lib/auth/jwt";
import { toActionError, type ActionResult } from "@/lib/api/problem";
import { loginSchema, registerSchema, type LoginInput, type RegisterInput } from "@/lib/validation/auth";

const UNAVAILABLE = "The service is unavailable. Please try again in a moment.";

export async function loginAction(values: LoginInput, next?: string): Promise<ActionResult> {
    const parsed = loginSchema.safeParse(values);
    if (!parsed.success) {
        return { message: "Please enter a valid email and password." };
    }

    const session = await signIn(parsed.data.email, parsed.data.password);
    if (session === "unavailable") {
        return { message: UNAVAILABLE };
    }
    if (!session) {
        return { message: "Invalid email or password." }; // same generic message as the backend
    }

    // redirect() throws, so it must stay outside any try/catch
    redirect(safeNext(next, session.isAdmin ? "/admin" : "/profile"));
}

export async function registerAction(values: RegisterInput): Promise<ActionResult> {
    const parsed = registerSchema.safeParse(values);
    if (!parsed.success) {
        const { fieldErrors } = z.flattenError(parsed.error);
        return {
            fieldErrors: Object.fromEntries(
                Object.entries(fieldErrors).map(([field, messages]) => [field, messages?.[0] ?? "Invalid value"]),
            ),
        };
    }

    const { email, password, displayName } = parsed.data; // confirmPassword stays in the frontend

    let result;
    try {
        result = await api.POST("/api/auth/register", { body: { email, password, displayName } });
    } catch {
        return { message: UNAVAILABLE };
    }

    if (result.response.status === 409) {
        return { fieldErrors: { email: "This email is already registered." } };
    }
    if (!result.response.ok) {
        return toActionError(result.error, "Registration failed. Please try again.");
    }

    // registered → log in right away, so the user doesn't type the password twice
    const session = await signIn(email, password);
    redirect(session && session !== "unavailable" ? "/profile" : "/login");
}

export async function logoutAction() {
    const jar = await cookies();
    const refreshToken = jar.get(REFRESH_COOKIE)?.value;

    if (refreshToken) {
        await api.POST("/api/auth/logout", { body: { refreshToken } }).catch(() => undefined);
    }

    jar.delete(ACCESS_COOKIE);
    jar.delete(REFRESH_COOKIE);
    redirect("/login");
}

// ---------- helpers (not exported → not callable from the browser) ----------

async function signIn(email: string, password: string): Promise<{ isAdmin: boolean } | "unavailable" | null> {
    const userAgent = (await headers()).get("user-agent") ?? "unknown";

    let data;
    try {
        ({ data } = await api.POST("/api/auth/login", {
            body: { email, password },
            headers: { "User-Agent": userAgent },
        }));
    } catch {
        return "unavailable"; // network error: backend down, DNS, ...
    }

    if (!data?.accessToken || !data.refreshToken) {
        return null;
    }

    const jar = await cookies();
    jar.set(accessCookie(data.accessToken, data.expiresIn ?? 900));
    jar.set(refreshCookie(data.refreshToken));

    return { isAdmin: rolesFrom(data.accessToken).includes("ADMIN") };
}

// Only relative paths on our own site: prevents open-redirect attacks.
// "//evil.com" and "/\evil.com" are both treated as protocol-relative URLs by browsers.
function safeNext(next: string | undefined, fallback: string): string {
    if (next && next.startsWith("/") && !next.startsWith("//") && !next.startsWith("/\\")) {
        return next;
    }
    return fallback;
}
