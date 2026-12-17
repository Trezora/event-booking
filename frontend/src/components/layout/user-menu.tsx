"use client";

import Link from "next/link";
import { useTransition } from "react";
import { LogOut, Shield, User } from "lucide-react";
import { logoutAction } from "@/app/actions/auth";
import { Button } from "@/components/ui/button";
import {
    DropdownMenu,
    DropdownMenuContent,
    DropdownMenuGroup,
    DropdownMenuItem,
    DropdownMenuLabel,
    DropdownMenuLinkItem,
    DropdownMenuSeparator,
    DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";

type UserMenuProps = {
    displayName: string;
    email: string;
    isAdmin: boolean;
};

// "Ada Lovelace" → "AL", "Ada" → "AD"
function initialsOf(name: string): string {
    const words = name.trim().split(/\s+/).filter(Boolean);
    const initials = words.length > 1 ? words[0][0] + words[1][0] : (words[0] ?? "?").slice(0, 2);
    return initials.toUpperCase();
}

export function UserMenu({ displayName, email, isAdmin }: UserMenuProps) {
    const [pending, startTransition] = useTransition();

    return (
        <DropdownMenu>
            {/* Base UI uses `render` where Radix-based shadcn uses `asChild` */}
            <DropdownMenuTrigger render={<Button variant="ghost" size="sm" className="gap-2" />}>
                <span
                    aria-hidden
                    className="flex size-7 items-center justify-center rounded-full bg-primary text-xs font-medium text-primary-foreground"
                >
                    {initialsOf(displayName)}
                </span>
                <span className="hidden sm:inline">{displayName}</span>
                <span className="sr-only sm:hidden">Account menu</span>
            </DropdownMenuTrigger>

            <DropdownMenuContent align="end" className="w-56">
                {/* in Base UI the label is a group label, so it must sit inside a group */}
                <DropdownMenuGroup>
                    <DropdownMenuLabel>
                        <div className="truncate font-medium text-foreground">{displayName}</div>
                        <div className="truncate text-xs text-muted-foreground">{email}</div>
                    </DropdownMenuLabel>
                </DropdownMenuGroup>
                <DropdownMenuSeparator />

                <DropdownMenuLinkItem render={<Link href="/profile" />}>
                    <User /> Profile
                </DropdownMenuLinkItem>
                {isAdmin && (
                    <DropdownMenuLinkItem render={<Link href="/admin" />}>
                        <Shield /> Admin
                    </DropdownMenuLinkItem>
                )}
                <DropdownMenuSeparator />

                {/* stay open while signing out, so the pending label is visible */}
                <DropdownMenuItem
                    closeOnClick={false}
                    disabled={pending}
                    onClick={() => startTransition(() => logoutAction())}
                >
                    <LogOut /> {pending ? "Signing out..." : "Log out"}
                </DropdownMenuItem>
            </DropdownMenuContent>
        </DropdownMenu>
    );
}
