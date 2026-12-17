import type { Metadata } from "next";
import { Suspense } from "react";
import { UserFilters } from "./user-filters";
import { UsersTable } from "./users-table";

export const metadata: Metadata = { title: "Users" };

export default function AdminUsersPage({ searchParams }: PageProps<"/admin/users">) {
    return (
        <div className="space-y-6">
            <div>
                <h1 className="text-2xl font-semibold tracking-tight">Users</h1>
                <p className="text-sm text-muted-foreground">Search, inspect and manage accounts.</p>
            </div>

            {/* reads the URL → Suspense (Cache Components) */}
            <Suspense>
                <UserFilters />
            </Suspense>

            {/* pass the promise down un-awaited: only the table waits for the data */}
            <Suspense fallback={<div className="h-96 animate-pulse rounded-lg border bg-muted/40" />}>
                <UsersTable searchParams={searchParams} />
            </Suspense>
        </div>
    );
}
