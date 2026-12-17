import type { Metadata } from "next";
import { Suspense } from "react";
import Link from "next/link";
import { notFound } from "next/navigation";
import { api } from "@/lib/api/client";
import { authHeaders } from "@/lib/auth/session";
import { getCurrentUser } from "@/lib/auth/current-user";
import { formatDateTime } from "@/lib/format";
import { StatusBadge, isLoginLocked } from "@/components/admin/status-badge";
import { Badge } from "@/components/ui/badge";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { UserActions } from "./user-actions";

export const metadata: Metadata = { title: "User details" };

export default function AdminUserPage({ params }: PageProps<"/admin/users/[id]">) {
    return (
        <div className="space-y-6">
            <Link href="/admin/users" className="text-sm text-muted-foreground hover:text-foreground">
                ← Back to users
            </Link>
            <Suspense fallback={<div className="h-96 max-w-2xl animate-pulse rounded-lg border bg-muted/40" />}>
                <UserDetails params={params} />
            </Suspense>
        </div>
    );
}

async function UserDetails({ params }: { params: Promise<{ id: string }> }) {
    const { id } = await params;
    const headers = await authHeaders();

    // both requests run in parallel; getCurrentUser() is already cached from the header
    const [me, result] = await Promise.all([
        getCurrentUser(),
        api.GET("/api/users/{id}", { params: { path: { id } }, headers }),
    ]);

    const user = result.data;
    if (!user?.id) {
        // 404: unknown id, 400: malformed id. Anything else is a real failure, not "not found".
        if (result.response.status === 404 || result.response.status === 400) {
            notFound();
        }
        throw new Error(`GET /api/users/{id} failed with status ${result.response.status}`);
    }

    const roles = user.roles?.toSorted() ?? [];
    const locked = isLoginLocked(user.lockedUntil);
    // worth offering Unlock while locked, or to reset a non-zero failed-login counter
    const canUnlock = locked || (user.failedLoginCount ?? 0) > 0;

    return (
        <Card className="max-w-2xl">
            <CardHeader>
                <CardTitle className="flex items-center gap-3">
                    {user.displayName}
                    <StatusBadge status={user.status} locked={locked} />
                </CardTitle>
                <CardDescription>{user.email}</CardDescription>
            </CardHeader>

            <CardContent className="space-y-8">
                <dl className="grid grid-cols-[10rem_1fr] gap-y-3 text-sm">
                    <dt className="text-muted-foreground">Roles</dt>
                    <dd className="flex flex-wrap gap-1">
                        {roles.map((role) => (
                            <Badge key={role} variant="outline">
                                {role}
                            </Badge>
                        ))}
                    </dd>

                    <dt className="text-muted-foreground">Failed logins</dt>
                    <dd>{user.failedLoginCount ?? 0}</dd>

                    <dt className="text-muted-foreground">Locked until</dt>
                    <dd>{locked ? formatDateTime(user.lockedUntil) : "—"}</dd>

                    <dt className="text-muted-foreground">Last login</dt>
                    <dd>{formatDateTime(user.lastLoginAt)}</dd>

                    <dt className="text-muted-foreground">Email verified</dt>
                    <dd>{formatDateTime(user.emailVerifiedAt)}</dd>

                    <dt className="text-muted-foreground">Created</dt>
                    <dd>{formatDateTime(user.createdAt)}</dd>

                    <dt className="text-muted-foreground">User ID</dt>
                    <dd className="font-mono text-xs break-all">{user.id}</dd>
                </dl>

                <UserActions
                    userId={user.id}
                    status={user.status ?? "ACTIVE"}
                    roles={roles}
                    canUnlock={canUnlock}
                    isSelf={me?.id === user.id}
                />
            </CardContent>
        </Card>
    );
}
