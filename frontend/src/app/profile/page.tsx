import { Suspense } from "react";
import { redirect } from "next/navigation";
import { api } from "@/lib/api/client";
import { authHeaders } from "@/lib/auth/session";
import { logoutAction } from "@/app/actions/auth";
import { Button } from "@/components/ui/button";

export default function ProfilePage() {
    return (
        <main className="mx-auto mt-24 max-w-md p-6">
            {/* Cache Components: anything that reads cookies must render inside Suspense */}
            <Suspense fallback={<p>Loading...</p>}>
                <Profile />
            </Suspense>
        </main>
    );
}

async function Profile() {
    const { data } = await api.GET("/api/user", { headers: await authHeaders() });
    if (!data) {
        redirect("/login");
    }

    return (
        <div className="space-y-3">
            <h1 className="text-2xl font-semibold">Hello, {data.displayName}</h1>
            <p className="text-muted-foreground">{data.email}</p>
            <p>Roles: {data.roles?.join(", ")}</p>
            <form action={logoutAction}>
                <Button type="submit" variant="outline">Log out</Button>
            </form>
        </div>
    );
}