export type ActionResult =
    | { message?: string; fieldErrors?: Record<string, string> }
    | undefined;

type ProblemDetail = { detail?: unknown; errors?: unknown };

// Turns Spring's Problem Details into something a form can display.
// The keys of `errors` are the Java field names, which match the form field names.
export function toActionError(error: unknown, fallback: string): NonNullable<ActionResult> {
    const problem = (error ?? {}) as ProblemDetail;

    if (problem.errors && typeof problem.errors === "object") {
        const fieldErrors = Object.fromEntries(
            Object.entries(problem.errors).filter((entry): entry is [string, string] => typeof entry[1] === "string"),
        );
        if (Object.keys(fieldErrors).length > 0) {
            return { fieldErrors };
        }
    }
    return { message: typeof problem.detail === "string" ? problem.detail : fallback };
}
