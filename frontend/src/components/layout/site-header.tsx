import Link from "next/link";
import { getCurrentUser } from "@/lib/auth/current-user";
import { UserMenu } from "./user-menu";

// Server component: fetches the user on the server, ships no JS of its own.
// Only the dropdown (UserMenu) runs in the browser, and it gets plain strings, never tokens.
export async function SiteHeader() {
    const user = await getCurrentUser();
    const isAdmin = user?.roles?.includes("ADMIN") ?? false;

    return (
        <header className="border-b bg-background">
            <div className="mx-auto flex h-14 max-w-5xl items-center gap-6 px-6">
                <Link href="/" className="font-semibold tracking-tight">
                    Event Booking
                </Link>

                <nav className="flex items-center gap-4 text-sm text-muted-foreground">
                    <Link href="/profile" className="transition-colors hover:text-foreground">
                        Profile
                    </Link>
                    {isAdmin && (
                        <Link href="/admin" className="transition-colors hover:text-foreground">
                            Admin
                        </Link>
                    )}
                </nav>

                <div className="ml-auto">
                    {user && (
                        <UserMenu
                            displayName={user.displayName ?? "Account"}
                            email={user.email ?? ""}
                            isAdmin={isAdmin}
                        />
                    )}
                </div>
            </div>
        </header>
    );
}

// shown while the user is loading (same height → the layout doesn't jump)
export function SiteHeaderSkeleton() {
    return <header className="h-14 border-b bg-background" />;
}
