"use client";

import { useActionState } from "react";
import { useSearchParams } from "next/navigation";
import { loginAction, type LoginState } from "@/app/actions/auth";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";

export function LoginForm() {
    const [state, formAction, pending] = useActionState<LoginState, FormData>(loginAction, {});
    const next = useSearchParams().get("next") ?? "/profile";

    return (
        <form action={formAction} className="space-y-4">
            <input type="hidden" name="next" value={next} />
            <Input name="email" type="email" placeholder="Email" required />
            <Input name="password" type="password" placeholder="Password" required />
            {state.error && <p className="text-sm text-destructive">{state.error}</p>}
            <Button type="submit" className="w-full" disabled={pending}>
                {pending ? "Signing in..." : "Sign in"}
            </Button>
        </form>
    );
}