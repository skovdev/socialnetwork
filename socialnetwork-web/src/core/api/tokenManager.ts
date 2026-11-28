/**
 * Holds the short-lived access token in memory only. The refresh token never reaches JavaScript: the API
 * keeps it in an HttpOnly cookie, so an injected script cannot steal a long-lived session.
 */
const LEGACY_REFRESH_TOKEN_STORAGE_KEY = "socialnetwork.refreshToken";

// Earlier versions stored the refresh token in localStorage; remove any copy left behind.
localStorage.removeItem(LEGACY_REFRESH_TOKEN_STORAGE_KEY);

let accessToken: string | null = null;

export const tokenManager = {
    getAccessToken(): string | null {
        return accessToken;
    },

    setAccessToken(newAccessToken: string): void {
        accessToken = newAccessToken;
    },

    clear(): void {
        accessToken = null;
    },
};
