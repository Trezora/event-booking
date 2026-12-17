// Reads claims WITHOUT verifying the signature: only for routing/UX decisions.
// Authorization is always enforced by the backend, which does verify the token.
export function rolesFrom(accessToken: string): string[] {
    try {
        const payload = accessToken.split(".")[1].replace(/-/g, "+").replace(/_/g, "/");
        const claims = JSON.parse(atob(payload));
        return Array.isArray(claims.roles) ? claims.roles : [];
    } catch {
        return [];
    }
}
