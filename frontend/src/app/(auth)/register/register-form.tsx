"use client";

import { useState, useTransition } from "react";
import Link from "next/link";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { registerAction } from "@/app/actions/auth";
import { registerSchema, type RegisterInput } from "@/lib/validation/auth";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Field, FieldError, FieldGroup, FieldLabel } from "@/components/ui/field";

const defaultValues: RegisterInput = { displayName: "", email: "", password: "", confirmPassword: "" };

function isFormField(field: string): field is keyof RegisterInput {
    return field in defaultValues;
}

export function RegisterForm() {
    const [pending, startTransition] = useTransition();
    const [formError, setFormError] = useState<string>();

    const form = useForm<RegisterInput>({
        resolver: zodResolver(registerSchema),
        defaultValues,
    });
    const { errors } = form.formState;

    const onSubmit = form.handleSubmit((values) => {
        setFormError(undefined);
        startTransition(async () => {
            const result = await registerAction(values); // on success the action redirects
            if (!result) {
                return;
            }

            // errors from the SERVER (zod again, or Spring's Problem Details) → onto the right fields
            const unmatched: string[] = [];
            for (const [field, message] of Object.entries(result.fieldErrors ?? {})) {
                if (isFormField(field)) {
                    form.setError(field, { message }, { shouldFocus: true });
                } else {
                    unmatched.push(message); // a field the form doesn't have: still show it
                }
            }

            const message = [result.message, ...unmatched].filter(Boolean).join(" ");
            if (message) {
                setFormError(message);
            }
        });
    });

    return (
        <form onSubmit={onSubmit} noValidate>
            <FieldGroup>
                <Field data-invalid={!!errors.displayName}>
                    <FieldLabel htmlFor="displayName">Name</FieldLabel>
                    <Input
                        id="displayName"
                        autoComplete="name"
                        aria-invalid={!!errors.displayName}
                        {...form.register("displayName")}
                    />
                    <FieldError errors={[errors.displayName]} />
                </Field>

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
                        autoComplete="new-password"
                        aria-invalid={!!errors.password}
                        {...form.register("password")}
                    />
                    <FieldError errors={[errors.password]} />
                </Field>

                <Field data-invalid={!!errors.confirmPassword}>
                    <FieldLabel htmlFor="confirmPassword">Confirm password</FieldLabel>
                    <Input
                        id="confirmPassword"
                        type="password"
                        autoComplete="new-password"
                        aria-invalid={!!errors.confirmPassword}
                        {...form.register("confirmPassword")}
                    />
                    <FieldError errors={[errors.confirmPassword]} />
                </Field>

                {formError && (
                    <p role="alert" className="text-sm text-destructive">
                        {formError}
                    </p>
                )}

                <Button type="submit" className="w-full" disabled={pending}>
                    {pending ? "Creating account..." : "Create account"}
                </Button>

                <p className="text-center text-sm text-muted-foreground">
                    Already have an account?{" "}
                    <Link href="/login" className="underline underline-offset-4">
                        Sign in
                    </Link>
                </p>
            </FieldGroup>
        </form>
    );
}
