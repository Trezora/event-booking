const dateTime = new Intl.DateTimeFormat("en-GB", { dateStyle: "medium", timeStyle: "short" });
const date = new Intl.DateTimeFormat("en-GB", { dateStyle: "medium" });

export function formatDateTime(value?: string | null) {
    return value ? dateTime.format(new Date(value)) : "—";
}

export function formatDate(value?: string | null) {
    return value ? date.format(new Date(value)) : "—";
}
