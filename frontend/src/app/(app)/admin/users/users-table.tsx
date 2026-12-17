import Link from "next/link";
import type { paths } from "@/lib/api/schema";
import { api } from "@/lib/api/client";
import { authHeaders } from "@/lib/auth/session";
import { formatDate } from "@/lib/format";
import { StatusBadge, isLoginLocked } from "@/components/admin/status-badge";
import { Badge } from "@/components/ui/badge";
import { buttonVariants } from "@/components/ui/button";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";

type SearchParams = Promise<Record<string, string | string[] | undefined>>;
type UsersQuery = NonNullable<paths["/api/users"]["get"]["parameters"]["query"]>;

const PAGE_SIZE = 10;
const STATUSES = ["ACTIVE", "LOCKED", "DISABLED"] as const satisfies readonly NonNullable<UsersQuery["status"]>[];
const ROLES = ["ATTENDEE", "ORGANIZER", "ADMIN"] as const satisfies readonly NonNullable<UsersQuery["role"]>[];

function first(value: string | string[] | undefined) {
    return Array.isArray(value) ? value[0] : value;
}

// The URL is user input: unknown values are dropped instead of being sent to Spring (which would 400)
function oneOf<T extends string>(allowed: readonly T[], value: string | undefined): T | undefined {
    return allowed.includes(value as T) ? (value as T) : undefined;
}

export async function UsersTable({ searchParams }: { searchParams: SearchParams }) {
    const params = await searchParams;
    const filters = {
        email: first(params.email)?.trim() || undefined,
        status: oneOf(STATUSES, first(params.status)),
        role: oneOf(ROLES, first(params.role)),
    };
    const page = Math.max(0, Math.floor(Number(first(params.page))) || 0);

    const query: UsersQuery = { ...filters, page, size: PAGE_SIZE };
    const { data } = await api.GET("/api/users", { params: { query }, headers: await authHeaders() });

    if (!data) {
        return <p className="text-sm text-destructive">Could not load users.</p>;
    }

    const users = data.content ?? [];
    const totalPages = data.totalPages ?? 0;

    // keeps the current filters when changing pages
    function pageHref(target: number) {
        const sp = new URLSearchParams();
        for (const [key, value] of Object.entries(filters)) {
            if (value) sp.set(key, value);
        }
        if (target > 0) sp.set("page", String(target));
        const qs = sp.toString();
        return qs ? `/admin/users?${qs}` : "/admin/users";
    }

    return (
        <div className="space-y-4">
            <div className="rounded-lg border bg-background">
                <Table>
                    <TableHeader>
                        <TableRow>
                            <TableHead>Email</TableHead>
                            <TableHead>Name</TableHead>
                            <TableHead>Roles</TableHead>
                            <TableHead>Status</TableHead>
                            <TableHead>Joined</TableHead>
                        </TableRow>
                    </TableHeader>
                    <TableBody>
                        {users.length === 0 && (
                            <TableRow>
                                <TableCell colSpan={5} className="py-10 text-center text-muted-foreground">
                                    No users match these filters.
                                </TableCell>
                            </TableRow>
                        )}
                        {users.map((user) => (
                            <TableRow key={user.id}>
                                <TableCell>
                                    <Link href={`/admin/users/${user.id}`} className="font-medium hover:underline">
                                        {user.email}
                                    </Link>
                                </TableCell>
                                <TableCell>{user.displayName}</TableCell>
                                <TableCell>
                                    <div className="flex flex-wrap gap-1">
                                        {user.roles?.toSorted().map((role) => (
                                            <Badge key={role} variant="outline">
                                                {role}
                                            </Badge>
                                        ))}
                                    </div>
                                </TableCell>
                                <TableCell>
                                    <StatusBadge status={user.status} locked={isLoginLocked(user.lockedUntil)} />
                                </TableCell>
                                <TableCell className="text-muted-foreground">{formatDate(user.createdAt)}</TableCell>
                            </TableRow>
                        ))}
                    </TableBody>
                </Table>
            </div>

            <div className="flex items-center justify-between text-sm text-muted-foreground">
                <span>
                    {data.totalElements ?? 0} users · page {totalPages === 0 ? 0 : page + 1} of {totalPages}
                </span>
                <nav aria-label="Pagination" className="flex gap-2">
                    {page > 0 && (
                        <Link
                            href={pageHref(Math.min(page - 1, Math.max(totalPages - 1, 0)))}
                            className={buttonVariants({ variant: "outline", size: "sm" })}
                        >
                            Previous
                        </Link>
                    )}
                    {page + 1 < totalPages && (
                        <Link href={pageHref(page + 1)} className={buttonVariants({ variant: "outline", size: "sm" })}>
                            Next
                        </Link>
                    )}
                </nav>
            </div>
        </div>
    );
}
