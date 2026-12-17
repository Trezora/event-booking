import type { Metadata } from "next";

export const metadata: Metadata = { title: "Admin" };

export default function AdminPage() {
    return (
        <div className="space-y-2">
            <h1 className="text-2xl font-semibold tracking-tight">Admin</h1>
            <p className="text-muted-foreground">User management comes in F7.</p>
        </div>
    );
}
