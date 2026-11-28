import { apiRequest, refreshAccessToken } from "../../core/api/httpClient";
import { tokenManager } from "../../core/api/tokenManager";

import type {
    ChangePasswordRequest,
    DeleteAccountRequest,
    LoginRequest,
    RegisterRequest,
    TokenResponse,
} from "../types";

export const authApi = {
    async register(request: RegisterRequest): Promise<void> {
        await apiRequest<void>("/api/v1/auth/register", { method: "POST", body: request, auth: false });
    },

    async verify(token: string): Promise<void> {
        await apiRequest<void>("/api/v1/auth/verify", { method: "POST", body: { token }, auth: false });
    },

    async resendVerification(email: string): Promise<void> {
        await apiRequest<void>("/api/v1/auth/resend-verification", {
            method: "POST",
            body: { email },
            auth: false,
        });
    },

    async login(request: LoginRequest): Promise<TokenResponse> {
        const response = await apiRequest<TokenResponse>("/api/v1/auth/login", {
            method: "POST",
            body: request,
            auth: false,
        });
        // The refresh token is set by the API as an HttpOnly cookie; only the access token is in the body.
        tokenManager.setAccessToken(response.data.accessToken);
        return response.data;
    },

    /** Restores the session from the refresh-token cookie. Resolves to whether the user is logged in. */
    refresh(): Promise<boolean> {
        return refreshAccessToken();
    },

    async logout(): Promise<void> {
        try {
            await apiRequest<void>("/api/v1/auth/logout", { method: "POST" });
        } finally {
            tokenManager.clear();
        }
    },

    async changePassword(request: ChangePasswordRequest): Promise<void> {
        await apiRequest<void>("/api/v1/auth/password", { method: "PUT", body: request });
    },

    async deleteAccount(request: DeleteAccountRequest): Promise<void> {
        await apiRequest<void>("/api/v1/auth/account", { method: "DELETE", body: request });
        tokenManager.clear();
    },
};
