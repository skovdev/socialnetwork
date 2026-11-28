import { beforeEach, describe, expect, it } from "vitest";

import { ApiError, apiRequest } from "./httpClient";
import { tokenManager } from "./tokenManager";
import { authHeaderOf, jsonResponse, mockFetch } from "../../test/http";

describe("apiRequest", () => {
    beforeEach(() => {
        tokenManager.clear();
    });

    it("sends the access token and returns the response envelope", async () => {
        tokenManager.setTokens("access-1", "refresh-1");
        const fetchMock = mockFetch();
        fetchMock.mockResolvedValueOnce(jsonResponse(200, { id: "p1" }));

        const response = await apiRequest<{ id: string }>("/api/v1/posts/p1");

        expect(response.data).toEqual({ id: "p1" });
        expect(fetchMock).toHaveBeenCalledTimes(1);
        expect(fetchMock.mock.calls[0][0]).toBe("http://localhost:8080/api/v1/posts/p1");
        expect(authHeaderOf(fetchMock, 0)).toBe("Bearer access-1");
    });

    it("does not send a token when auth is disabled", async () => {
        tokenManager.setTokens("access-1", "refresh-1");
        const fetchMock = mockFetch();
        fetchMock.mockResolvedValueOnce(jsonResponse(200, null));

        await apiRequest("/api/v1/auth/register", { method: "POST", body: {}, auth: false });

        expect(authHeaderOf(fetchMock, 0)).toBeUndefined();
    });

    it("throws an ApiError carrying the backend's message, status and field errors", async () => {
        const fetchMock = mockFetch();
        fetchMock.mockResolvedValueOnce(
            jsonResponse(400, null, { message: "Validation failed", errorCode: "VALIDATION_ERROR", errors: ["content: must not be blank"] }),
        );

        const error = await apiRequest("/api/v1/posts", { method: "POST", body: {} }).catch((e: unknown) => e);

        expect(error).toBeInstanceOf(ApiError);
        expect(error).toMatchObject({
            message: "Validation failed",
            status: 400,
            errorCode: "VALIDATION_ERROR",
            errors: ["content: must not be blank"],
        });
    });

    it("returns undefined data for 204 No Content", async () => {
        const fetchMock = mockFetch();
        fetchMock.mockResolvedValueOnce(new Response(null, { status: 204 }));

        const response = await apiRequest<void>("/api/v1/posts/p1", { method: "DELETE" });

        expect(response.status).toBe(204);
        expect(response.data).toBeUndefined();
    });

    it("refreshes the access token once on 401 and retries the request with the new token", async () => {
        tokenManager.setTokens("expired", "refresh-1");
        const fetchMock = mockFetch();
        fetchMock
            .mockResolvedValueOnce(jsonResponse(401, null))
            .mockResolvedValueOnce(jsonResponse(200, { accessToken: "access-2", refreshToken: "refresh-2" }))
            .mockResolvedValueOnce(jsonResponse(200, { id: "p1" }));

        const response = await apiRequest<{ id: string }>("/api/v1/posts/p1");

        expect(response.data).toEqual({ id: "p1" });
        expect(fetchMock.mock.calls[1][0]).toBe("http://localhost:8080/api/v1/auth/refresh");
        expect(authHeaderOf(fetchMock, 2)).toBe("Bearer access-2");
        expect(tokenManager.getAccessToken()).toBe("access-2");
    });

    it("shares one refresh call between concurrent requests that hit 401", async () => {
        tokenManager.setTokens("expired", "refresh-1");
        const fetchMock = mockFetch();
        fetchMock.mockImplementation(async (input, init) => {
            const url = String(input);
            if (url.endsWith("/auth/refresh")) {
                return jsonResponse(200, { accessToken: "access-2", refreshToken: "refresh-2" });
            }
            const auth = new Headers(init?.headers).get("Authorization");
            return auth === "Bearer access-2" ? jsonResponse(200, url) : jsonResponse(401, null);
        });

        const [first, second] = await Promise.all([apiRequest("/api/v1/posts/a"), apiRequest("/api/v1/posts/b")]);

        expect(first.data).toBe("http://localhost:8080/api/v1/posts/a");
        expect(second.data).toBe("http://localhost:8080/api/v1/posts/b");
        const refreshCalls = fetchMock.mock.calls.filter(([url]) => String(url).endsWith("/auth/refresh"));
        expect(refreshCalls).toHaveLength(1);
    });

    it("clears the session and rethrows the 401 when the refresh fails", async () => {
        tokenManager.setTokens("expired", "refresh-1");
        const fetchMock = mockFetch();
        fetchMock
            .mockResolvedValueOnce(jsonResponse(401, null, { message: "Unauthorized" }))
            .mockResolvedValueOnce(jsonResponse(401, null, { message: "Refresh token not found" }));

        const error = await apiRequest("/api/v1/posts/p1").catch((e: unknown) => e);

        expect(error).toMatchObject({ status: 401, message: "Unauthorized" });
        expect(tokenManager.getAccessToken()).toBeNull();
        expect(fetchMock).toHaveBeenCalledTimes(2);
    });

    it("does not try to refresh for unauthenticated requests", async () => {
        const fetchMock = mockFetch();
        fetchMock.mockResolvedValueOnce(jsonResponse(401, null, { message: "Bad credentials" }));

        await expect(apiRequest("/api/v1/auth/login", { method: "POST", body: {}, auth: false })).rejects.toMatchObject({
            status: 401,
        });
        expect(fetchMock).toHaveBeenCalledTimes(1);
    });
});
