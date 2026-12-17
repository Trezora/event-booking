import { Badge } from "@/components/ui/badge";

// A login lock is temporary: the backend sets lockedUntil after too many failed logins
// and never clears it on expiry, so "locked" means "lockedUntil is in the future".
export function isLoginLocked(lockedUntil?: string | null): boolean {
    return Boolean(lockedUntil) && new Date(lockedUntil!).getTime() > Date.now();
}

export function StatusBadge({ status, locked = false }: { status?: string; locked?: boolean }) {
    if (status === "DISABLED") {
        return <Badge variant="destructive">Disabled</Badge>;
    }
    if (locked || status === "LOCKED") {
        return <Badge variant="outline">Locked</Badge>;
    }
    return <Badge variant="secondary">{status === "ACTIVE" ? "Active" : (status ?? "Unknown")}</Badge>;
}
