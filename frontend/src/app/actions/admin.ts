"use server";

// Every exported function here is a public POST endpoint. There is deliberately no "is admin"
// check: each action forwards the CALLER's own token, so a non-admin gets 403 from Spring.
// Authorization lives in one place: the backend (@PreAuthorize on AdminUserController).

import { revalidatePath } from "next/cache";
import { z } from "zod";
import { api } from "@/lib/api/client";
import { authHeaders } from "@/lib/auth/session";
import { toActionError, type ActionResult } from "@/lib/api/problem";

const idSchema = z.uuid();
const roleSchema = z.enum(["ATTENDEE", "ORGANIZER", "ADMIN"]);
type Role = z.infer<typeof roleSchema>;

type CommandResult = { response: Response; error?: unknown };

// Shared path for every admin command: call Spring, map errors (e.g. 409 guardrails),
// or re-render the pages that show this user so they pick up the change.
async function command(id: string, fallback: string, call: () => Promise<CommandResult>): Promise<ActionResult> {
    let result: CommandResult;
    try {
        result = await call();
    } catch {
        return { message: "The service is unavailable. Please try again in a moment." };
    }

    if (!result.response.ok) {
        return toActionError(result.error, fallback);
    }
    revalidatePath(`/admin/users/${id}`);
    revalidatePath("/admin/users");
    return undefined;
}

export async function disableUserAction(id: string): Promise<ActionResult> {
    if (!idSchema.safeParse(id).success) return { message: "Invalid user id." };
    const headers = await authHeaders();
    return command(id, "Could not disable the user.", () =>
        api.POST("/api/users/{id}/disable", { params: { path: { id } }, headers }),
    );
}

export async function enableUserAction(id: string): Promise<ActionResult> {
    if (!idSchema.safeParse(id).success) return { message: "Invalid user id." };
    const headers = await authHeaders();
    return command(id, "Could not enable the user.", () =>
        api.POST("/api/users/{id}/enable", { params: { path: { id } }, headers }),
    );
}

export async function unlockUserAction(id: string): Promise<ActionResult> {
    if (!idSchema.safeParse(id).success) return { message: "Invalid user id." };
    const headers = await authHeaders();
    return command(id, "Could not unlock the user.", () =>
        api.POST("/api/users/{id}/unlock", { params: { path: { id } }, headers }),
    );
}

export async function grantRoleAction(id: string, role: Role): Promise<ActionResult> {
    if (!idSchema.safeParse(id).success || !roleSchema.safeParse(role).success) {
        return { message: "Invalid request." };
    }
    const headers = await authHeaders();
    return command(id, `Could not grant ${role}.`, () =>
        api.POST("/api/users/{id}/roles/{role}", { params: { path: { id, role } }, headers }),
    );
}

export async function revokeRoleAction(id: string, role: Role): Promise<ActionResult> {
    if (!idSchema.safeParse(id).success || !roleSchema.safeParse(role).success) {
        return { message: "Invalid request." };
    }
    const headers = await authHeaders();
    return command(id, `Could not revoke ${role}.`, () =>
        api.DELETE("/api/users/{id}/roles/{role}", { params: { path: { id, role } }, headers }),
    );
}
