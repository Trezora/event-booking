import type { Metadata } from "next";
import { Suspense } from "react";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { LoginForm } from "./login-form";

export const metadata: Metadata = { title: "Sign in" };

export default function LoginPage() {
    return (
        <Card>
            <CardHeader>
                <CardTitle className="text-xl">Sign in</CardTitle>
                <CardDescription>Welcome back to Event Booking</CardDescription>
            </CardHeader>
            <CardContent>
                {/* the form reads ?next= from the URL → must be inside Suspense (Cache Components) */}
                <Suspense>
                    <LoginForm />
                </Suspense>
            </CardContent>
        </Card>
    );
}
