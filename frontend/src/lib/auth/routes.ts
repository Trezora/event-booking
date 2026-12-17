// Where requireUser() sends a request whose session Spring rejected.
// The proxy lets it through untouched (see proxy.ts), so it can't take part in a redirect loop.
export const SESSION_EXPIRED_PATH = "/auth/session-expired";
