import "server-only";
import { cookies } from "next/headers";
import { ACCESS_COOKIE } from "./cookies";

export async function authHeaders(): Promise<Record<string, string>> {
    const token = (await cookies()).get(ACCESS_COOKIE)?.value;
    return token ? { Authorization: `Bearer ${token}` } : {};
}