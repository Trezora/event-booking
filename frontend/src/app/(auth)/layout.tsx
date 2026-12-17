// Route group: shared layout for /login and /register; "(auth)" is not part of the URL.
export default function AuthLayout({ children }: LayoutProps<"/">) {
    return (
        <main className="flex min-h-screen items-center justify-center bg-muted/40 p-6">
            <div className="w-full max-w-sm">{children}</div>
        </main>
    );
}
