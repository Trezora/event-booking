import type { Metadata } from "next";
import { Suspense } from "react";
import { requireUser } from "@/lib/auth/current-user";
import { Badge } from "@/components/ui/badge";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";

export const metadata: Metadata = { title: "Profile" };

const dateFormat = new Intl.DateTimeFormat("en-GB", { dateStyle: "long" });

export default function ProfilePage() {
    return (
        <div className="space-y-6">
            <h1 className="text-2xl font-semibold tracking-tight">Profile</h1>
            {/* Cache Components: anything that reads cookies must render inside Suspense */}
            <Suspense fallback={<Card className="h-48 max-w-xl animate-pulse" />}>
                <ProfileCard />
            </Suspense>
        </div>
    );
}

async function ProfileCard() {
    const user = await requireUser(); // same request as the header → served from cache()

    return (
        <Card className="max-w-xl">
            <CardHeader>
                <CardTitle>{user.displayName}</CardTitle>
                <CardDescription>{user.email}</CardDescription>
            </CardHeader>
            <CardContent>
                <dl className="grid grid-cols-[8rem_1fr] gap-y-3 text-sm">
                    <dt className="text-muted-foreground">Roles</dt>
                    <dd className="flex flex-wrap gap-2">
                        {user.roles?.map((role) => (
                            <Badge key={role} variant={role === "ADMIN" ? "default" : "secondary"}>
                                {role}
                            </Badge>
                        ))}
                    </dd>

                    <dt className="text-muted-foreground">Member since</dt>
                    <dd>{user.createdAt ? dateFormat.format(new Date(user.createdAt)) : "—"}</dd>

                    <dt className="text-muted-foreground">User ID</dt>
                    <dd className="font-mono text-xs break-all">{user.id}</dd>
                </dl>
            </CardContent>
        </Card>
    );
}
