import "server-only";
import createClient from "openapi-fetch";
import type { paths } from "./schema";

const baseUrl = process.env.API_BASE_URL;
if (!baseUrl) {
    throw new Error("API_BASE_URL is not set (see .env.example)");
}

export const api = createClient<paths>({ baseUrl });