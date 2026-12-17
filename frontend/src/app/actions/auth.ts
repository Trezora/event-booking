"use server";

import { cookies, headers } from "next/headers";
import { redirect } from "next/navigation";
import { z } from "zod";
import { api } from "@/lib/api/client";
import { ACCESS_COOKIE, REFRESH_COOKIE, accessCookie, refreshCookie } from "@/lib/auth/cookies";

const loginSchema = z.object({
    email: z.email(),
    password: z.string().min(1),
});

export type LoginState = { error?: string };

export async function loginAction(_prev: LoginState, formData: FormData): Promise<LoginState> {
    const parsed = loginSchema.safeParse(Object.fromEntries(formData));
    if (!parsed.success) {
        return { error: "Please enter a valid email and password." };
    }

    const userAgent = (await headers()).get("user-agent") ?? "unknown";
    const { data } = await api.POST("/api/auth/login", {
        body: parsed.data,
        headers: { "User-Agent": userAgent },
    });

    if (!data?.accessToken || !data.refreshToken) {
        return { error: "Invalid email or password." }; // same generic message as the backend
    }

    const jar = await cookies();
    jar.set(accessCookie(data.accessToken, data.expiresIn ?? 900));
    jar.set(refreshCookie(data.refreshToken));

    redirect(safeNext(formData.get("next")));
}

function safeNext(next: FormDataEntryValue | null): string {
    if (typeof next === "string" && next.startsWith("/") && !next.startsWith("//")) {
        return next;
    }
    return "/profile";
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