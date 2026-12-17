import { Suspense } from "react";
import { SiteHeader, SiteHeaderSkeleton } from "@/components/layout/site-header";

// Route group: shared layout for signed-in pages; "(app)" is not part of the URL.
export default function AppLayout({ children }: LayoutProps<"/">) {
    return (
        <div className="min-h-screen bg-muted/20">
            {/* the header reads cookies → dynamic → Suspense (Cache Components) */}
            <Suspense fallback={<SiteHeaderSkeleton />}>
                <SiteHeader />
            </Suspense>
            <main className="mx-auto w-full max-w-5xl px-6 py-10">{children}</main>
        </div>
    );
}
