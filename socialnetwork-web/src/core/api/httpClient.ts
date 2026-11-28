import { env } from "../config/env";
import { tokenManager } from "./tokenManager";

export interface ApiResponse<T> {
    timestamp: string;
    status: number;
    message: string;
    errorCode: string | null;
    data: T;
    errors: string[];
}

export class ApiError extends Error {
    readonly status: number;
    readonly errorCode: string | null;
    readonly errors: string[];

    constructor(message: string, status: number, errorCode: string | null, errors: string[]) {
        super(message);
        this.name = "ApiError";
        this.status = status;
        this.errorCode = errorCode;
        this.errors = errors;
    }
}

interface RequestOptions {
    method?: "GET" | "POST" | "PUT" | "PATCH" | "DELETE";
    body?: unknown;
    /** Attach the Authorization header. Defaults to true. */
    auth?: boolean;
    /** Skip the automatic refresh-and-retry on 401 (used by the refresh call itself). */
    skipRefresh?: boolean;
}

async function rawRequest<T>(path: string, options: RequestOptions): Promise<ApiResponse<T>> {
    const isFormData = options.body instanceof FormData;
    const headers: Record<string, string> = isFormData ? {} : { "Content-Type": "application/json" };
    if (options.auth !== false) {
        const accessToken = tokenManager.getAccessToken();
        if (accessToken) {
            headers.Authorization = `Bearer ${accessToken}`;
        }
    }

    const response = await fetch(`${env.apiBaseUrl}${path}`, {
        method: options.method ?? "GET",
        headers,
        // Sends and accepts the HttpOnly refresh-token cookie. The API scopes that cookie to
        // /api/v1/auth, so other requests do not carry it.
        credentials: "include",
        body: options.body === undefined ? undefined : isFormData ? (options.body as FormData) : JSON.stringify(options.body),
    });

    if (response.status === 204) {
        return { timestamp: "", status: 204, message: "", errorCode: null, data: undefined as T, errors: [] };
    }

    const payload = (await response.json()) as ApiResponse<T>;

    if (!response.ok) {
        throw new ApiError(payload.message ?? "Request failed", response.status, payload.errorCode, payload.errors ?? []);
    }

    return payload;
}

// Shared by all callers (concurrent 401s and the session restore on startup) so only one
// /auth/refresh request is ever in flight at a time. Without this, two requests racing on the same
// expired access token would each rotate the refresh token, and the loser would be logged out.
let refreshInFlight: Promise<boolean> | null = null;

/**
 * Exchanges the refresh-token cookie for a new access token. Resolves to false (and clears the access
 * token) when there is no valid session, e.g. no cookie, or it expired or was revoked.
 */
export async function refreshAccessToken(): Promise<boolean> {
    if (refreshInFlight) {
        return refreshInFlight;
    }

    refreshInFlight = doRefreshAccessToken().finally(() => {
        refreshInFlight = null;
    });
    return refreshInFlight;
}

async function doRefreshAccessToken(): Promise<boolean> {
    try {
        // No body: the refresh token travels in the HttpOnly cookie. rawRequest still sends
        // Content-Type: application/json, which the API requires on this endpoint.
        const response = await rawRequest<{ accessToken: string; expiresIn: number }>("/api/v1/auth/refresh", {
            method: "POST",
            auth: false,
            skipRefresh: true,
        });
        tokenManager.setAccessToken(response.data.accessToken);
        return true;
    } catch {
        tokenManager.clear();
        return false;
    }
}

/**
 * Performs an authenticated API request, transparently retrying once via the
 * refresh-token flow if the access token has expired (401).
 */
export async function apiRequest<T>(path: string, options: RequestOptions = {}): Promise<ApiResponse<T>> {
    try {
        return await rawRequest<T>(path, options);
    } catch (error) {
        const isUnauthorized = error instanceof ApiError && error.status === 401;
        if (isUnauthorized && !options.skipRefresh && options.auth !== false) {
            const refreshed = await refreshAccessToken();
            if (refreshed) {
                return rawRequest<T>(path, options);
            }
        }
        throw error;
    }
}
