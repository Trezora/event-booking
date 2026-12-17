import { z } from "zod";

// Mirrors the Bean Validation rules of the backend's RegisterRequest / LoginRequest.
// Keep these in sync: Spring's @Valid stays the final authority.

export const loginSchema = z.object({
    email: z.email("Enter a valid email"),
    password: z.string().min(1, "Password is required"),
});

export const registerSchema = z
    .object({
        // backend: @NotBlank @Size(max = 100)
        displayName: z.string().trim().min(1, "Name is required").max(100, "At most 100 characters"),
        // backend: @NotBlank @Email @Size(max = 320)
        email: z.email("Enter a valid email").max(320, "At most 320 characters"),
        // backend: @NotBlank @Size(min = 8, max = 72); bcrypt only uses the first 72 bytes
        password: z.string().min(8, "At least 8 characters").max(72, "At most 72 characters"),
        // frontend only, never sent to the backend
        confirmPassword: z.string(),
    })
    .refine((data) => data.password === data.confirmPassword, {
        message: "Passwords do not match",
        path: ["confirmPassword"],
    });

export type LoginInput = z.infer<typeof loginSchema>;
export type RegisterInput = z.infer<typeof registerSchema>;
