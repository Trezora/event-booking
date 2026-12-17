"use client";

import { useState, useTransition } from "react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { loginAction } from "@/app/actions/auth";
import { loginSchema, type LoginInput } from "@/lib/validation/auth";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Field, FieldError, FieldGroup, FieldLabel } from "@/components/ui/field";

export function LoginForm() {
    const next = useSearchParams().get("next") ?? undefined;
    const [pending, startTransition] = useTransition();
    const [formError, setFormError] = useState<string>();

    const form = useForm<LoginInput>({
        resolver: zodResolver(loginSchema),
        defaultValues: { email: "", password: "" },
    });
    const { errors } = form.formState;

    const onSubmit = form.handleSubmit((values) => {
        setFormError(undefined);
        startTransition(async () => {
            const result = await loginAction(values, next); // on success the action redirects
            if (result?.message) {
                setFormError(result.message);
            }
        });
    });

    return (
        // noValidate: no browser popups, every message comes from zod and looks the same
        <form onSubmit={onSubmit} noValidate>
            <FieldGroup>
                <Field data-invalid={!!errors.email}>
                    <FieldLabel htmlFor="email">Email</FieldLabel>
                    <Input
                        id="email"
                        type="email"
                        autoComplete="email"
                        aria-invalid={!!errors.email}
                        {...form.register("email")}
                    />
                    <FieldError errors={[errors.email]} />
                </Field>

                <Field data-invalid={!!errors.password}>
                    <FieldLabel htmlFor="password">Password</FieldLabel>
                    <Input
                        id="password"
                        type="password"
                        autoComplete="current-password"
                        aria-invalid={!!errors.password}
                        {...form.register("password")}
                    />
                    <FieldError errors={[errors.password]} />
                </Field>

                {formError && (
                    <p role="alert" className="text-sm text-destructive">
                        {formError}
                    </p>
                )}

                <Button type="submit" className="w-full" disabled={pending}>
                    {pending ? "Signing in..." : "Sign in"}
                </Button>

                <p className="text-center text-sm text-muted-foreground">
                    No account yet?{" "}
                    <Link href="/register" className="underline underline-offset-4">
                        Create one
                    </Link>
                </p>
            </FieldGroup>
        </form>
    );
}
