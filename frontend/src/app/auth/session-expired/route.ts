import { redirect } from "next/navigation";
import { getCurrentUser } from "@/lib/auth/current-user";
import { endSession } from "@/lib/auth/session";

// requireUser() lands here when Spring rejects a session whose cookie is still present.
// A Server Component can't delete cookies, so a Route Handler does it, then sends the user to /login.
//
// This is a GET, so any site could link here. That's why the session is checked again first:
// a valid session is left alone, so such a link can't log anyone out.
export async function GET() {
    const user = await getCurrentUser();
    if (user) {
        redirect("/profile");
    }

    await endSession();
    redirect("/login");
}
