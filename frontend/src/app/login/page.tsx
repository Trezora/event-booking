import { Suspense } from "react";
import { LoginForm } from "./login-form";

export default function LoginPage() {
    return (
        <main className="mx-auto mt-24 max-w-sm space-y-6 p-6">
            <h1 className="text-2xl font-semibold">Sign in</h1>
            <Suspense>
                <LoginForm />
            </Suspense>
        </main>
    );
}