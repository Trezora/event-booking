import "server-only";
import { cookies } from "next/headers";
import { api } from "@/lib/api/client";
import { ACCESS_COOKIE, REFRESH_COOKIE } from "./cookies";

export async function authHeaders(): Promise<Record<string, string>> {
    const token = (await cookies()).get(ACCESS_COOKIE)?.value;
    return token ? { Authorization: `Bearer ${token}` } : {};
}

// Revokes the refresh token in Spring (best effort) and clears both cookies.
// Only callable where cookies can be written: Server Actions and Route Handlers.
export async function endSession() {
    const jar = await cookies();
    const refreshToken = jar.get(REFRESH_COOKIE)?.value;

    if (refreshToken) {
        await api.POST("/api/auth/logout", { body: { refreshToken } }).catch(() => undefined);
    }

    jar.delete(ACCESS_COOKIE);
    jar.delete(REFRESH_COOKIE);
}
