import "server-only";
import { cache } from "react";
import { redirect } from "next/navigation";
import { api } from "@/lib/api/client";
import { authHeaders } from "./session";
import { SESSION_EXPIRED_PATH } from "./routes";

// React's cache() memoizes per request: the header and the page both call this,
// but Spring is called only once per page load (like a scoped service in .NET).
//
// null      → no session, or Spring rejected it (401: bad/expired token, 404: user deleted)
// throws    → anything else (5xx, network): an outage must not look like a logout
export const getCurrentUser = cache(async () => {
    const headers = await authHeaders();
    if (!headers.Authorization) {
        return null;
    }

    const { data, response } = await api.GET("/api/user", { headers });
    if (data) {
        return data;
    }
    if (response.status === 401 || response.status === 404) {
        return null;
    }
    throw new Error(`GET /api/user failed with status ${response.status}`);
});

export async function requireUser() {
    const user = await getCurrentUser();
    if (!user) {
        // NOT straight to /login: the cookie is still there, so the proxy would bounce
        // the browser back here forever. This route handler clears it first.
        redirect(SESSION_EXPIRED_PATH);
    }
    return user;
}
