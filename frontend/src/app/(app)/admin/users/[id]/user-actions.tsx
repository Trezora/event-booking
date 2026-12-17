"use client";

import { useTransition } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import {
    disableUserAction,
    enableUserAction,
    grantRoleAction,
    revokeRoleAction,
    unlockUserAction,
} from "@/app/actions/admin";
import type { ActionResult } from "@/lib/api/problem";

const MANAGED_ROLES = ["ORGANIZER", "ADMIN"] as const;

type UserActionsProps = {
    userId: string;
    status: string;
    roles: string[];
    canUnlock: boolean;
    isSelf: boolean;
};

export function UserActions({ userId, status, roles, canUnlock, isSelf }: UserActionsProps) {
    const [pending, startTransition] = useTransition();
    const isDisabled = status === "DISABLED";

    function run(action: () => Promise<ActionResult>, successMessage: string) {
        startTransition(async () => {
            const result = await action();
            if (result) {
                // e.g. a 409 guardrail from Spring ("cannot revoke your own ADMIN role")
                const message = result.message ?? Object.values(result.fieldErrors ?? {})[0];
                toast.error(message ?? "The request failed.");
            } else {
                toast.success(successMessage);
            }
        });
    }

    // UX only: don't offer actions that will always fail. The backend enforces the same rules (409).
    return (
        <div className="space-y-6 border-t pt-6">
            <section className="space-y-3">
                <h3 className="text-sm font-medium">Account</h3>
                <div className="flex flex-wrap gap-2">
                    {isDisabled ? (
                        <Button disabled={pending} onClick={() => run(() => enableUserAction(userId), "User enabled")}>
                            Enable
                        </Button>
                    ) : (
                        <Button
                            variant="destructive"
                            disabled={pending || isSelf}
                            onClick={() => {
                                if (window.confirm("Disable this user? All their sessions will be ended.")) {
                                    run(() => disableUserAction(userId), "User disabled, all sessions revoked");
                                }
                            }}
                        >
                            Disable
                        </Button>
                    )}
                    <Button
                        variant="outline"
                        disabled={pending || !canUnlock}
                        onClick={() => run(() => unlockUserAction(userId), "Login lock cleared")}
                    >
                        Unlock
                    </Button>
                </div>
            </section>

            <section className="space-y-3">
                <h3 className="text-sm font-medium">Roles</h3>
                <div className="flex flex-wrap gap-2">
                    {MANAGED_ROLES.map((role) => {
                        const hasRole = roles.includes(role);
                        return (
                            <Button
                                key={role}
                                variant={hasRole ? "secondary" : "outline"}
                                disabled={pending || isSelf}
                                onClick={() =>
                                    run(
                                        () => (hasRole ? revokeRoleAction(userId, role) : grantRoleAction(userId, role)),
                                        hasRole ? `${role} removed` : `${role} granted`,
                                    )
                                }
                            >
                                {hasRole ? `Remove ${role}` : `Make ${role}`}
                            </Button>
                        );
                    })}
                </div>
                <p className="text-xs text-muted-foreground">
                    {isSelf
                        ? "You can't disable or change the roles of your own account."
                        : "Role changes apply on the user's next token refresh (at most 15 minutes) or next login."}
                </p>
            </section>
        </div>
    );
}
