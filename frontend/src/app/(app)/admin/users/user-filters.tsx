"use client";

import { useState, useTransition } from "react";
import { usePathname, useRouter, useSearchParams } from "next/navigation";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";

const selectClass =
    "h-9 rounded-md border border-input bg-background px-3 text-sm shadow-xs outline-none focus-visible:ring-2 focus-visible:ring-ring";

export function UserFilters() {
    const router = useRouter();
    const pathname = usePathname();
    const searchParams = useSearchParams();
    const [pending, startTransition] = useTransition();

    // The URL is the single source of truth. The email box is the only local state (so typing
    // doesn't fire a request per keystroke); when the URL changes from outside, e.g. the back
    // button, the box follows it. This is React's "adjust state when a prop changes" pattern.
    const urlEmail = searchParams.get("email") ?? "";
    const [email, setEmail] = useState(urlEmail);
    const [syncedEmail, setSyncedEmail] = useState(urlEmail);
    if (urlEmail !== syncedEmail) {
        setSyncedEmail(urlEmail);
        setEmail(urlEmail);
    }

    function update(key: string, value: string) {
        const params = new URLSearchParams(searchParams.toString());
        if (value) {
            params.set(key, value);
        } else {
            params.delete(key);
        }
        params.delete("page"); // new filter → back to the first page
        const query = params.toString();
        // replace, not push: changing filters shouldn't fill the back-button history
        startTransition(() => router.replace(query ? `${pathname}?${query}` : pathname));
    }

    return (
        <form
            role="search"
            className="flex flex-wrap items-center gap-3"
            onSubmit={(event) => {
                event.preventDefault();
                update("email", email.trim());
            }}
        >
            <Input
                type="search"
                aria-label="Search by email"
                className="w-64"
                placeholder="Search by email"
                value={email}
                onChange={(event) => setEmail(event.target.value)}
            />

            <select
                aria-label="Status"
                className={selectClass}
                value={searchParams.get("status") ?? ""}
                onChange={(event) => update("status", event.target.value)}
            >
                <option value="">All statuses</option>
                <option value="ACTIVE">Active</option>
                <option value="DISABLED">Disabled</option>
            </select>

            <select
                aria-label="Role"
                className={selectClass}
                value={searchParams.get("role") ?? ""}
                onChange={(event) => update("role", event.target.value)}
            >
                <option value="">All roles</option>
                <option value="ATTENDEE">Attendee</option>
                <option value="ORGANIZER">Organizer</option>
                <option value="ADMIN">Admin</option>
            </select>

            <Button type="submit" variant="secondary" disabled={pending}>
                {pending ? "Searching..." : "Search"}
            </Button>
        </form>
    );
}
