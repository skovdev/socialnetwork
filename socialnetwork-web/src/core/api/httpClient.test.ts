import { beforeEach, describe, expect, it } from "vitest";

import { ApiError, apiRequest, refreshAccessToken } from "./httpClient";
import { tokenManager } from "./tokenManager";
import { authHeaderOf, jsonResponse, mockFetch } from "../../test/http";

describe("apiRequest", () => {
    beforeEach(() => {
        tokenManager.clear();
    });

    it("sends the access token and returns the response envelope", async () => {
        tokenManager.setAccessToken("access-1");
        const fetchMock = mockFetch();
        fetchMock.mockResolvedValueOnce(jsonResponse(200, { id: "p1" }));

        const response = await apiRequest<{ id: string }>("/api/v1/posts/p1");

        expect(response.data).toEqual({ id: "p1" });
        expect(fetchMock).toHaveBeenCalledTimes(1);
        expect(fetchMock.mock.calls[0][0]).toBe("http://localhost:8080/api/v1/posts/p1");
        expect(authHeaderOf(fetchMock, 0)).toBe("Bearer access-1");
    });

    it("does not send a token when auth is disabled", async () => {
        tokenManager.setAccessToken("access-1");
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
        tokenManager.setAccessToken("expired");
        const fetchMock = mockFetch();
        fetchMock
            .mockResolvedValueOnce(jsonResponse(401, null))
            .mockResolvedValueOnce(jsonResponse(200, { accessToken: "access-2", expiresIn: 3600 }))
            .mockResolvedValueOnce(jsonResponse(200, { id: "p1" }));

        const response = await apiRequest<{ id: string }>("/api/v1/posts/p1");

        expect(response.data).toEqual({ id: "p1" });
        expect(fetchMock.mock.calls[1][0]).toBe("http://localhost:8080/api/v1/auth/refresh");
        expect(authHeaderOf(fetchMock, 2)).toBe("Bearer access-2");
        expect(tokenManager.getAccessToken()).toBe("access-2");
    });

    it("shares one refresh call between concurrent requests that hit 401", async () => {
        tokenManager.setAccessToken("expired");
        const fetchMock = mockFetch();
        fetchMock.mockImplementation(async (input, init) => {
            const url = String(input);
            if (url.endsWith("/auth/refresh")) {
                return jsonResponse(200, { accessToken: "access-2", expiresIn: 3600 });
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
        tokenManager.setAccessToken("expired");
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

    it("sends cookies with every request so the HttpOnly refresh cookie reaches the API", async () => {
        const fetchMock = mockFetch();
        fetchMock.mockResolvedValueOnce(jsonResponse(200, null));

        await apiRequest("/api/v1/posts");

        expect(fetchMock.mock.calls[0][1]?.credentials).toBe("include");
    });
});

describe("refreshAccessToken", () => {
    beforeEach(() => {
        tokenManager.clear();
    });

    it("POSTs to /auth/refresh as JSON with no body and stores the new access token in memory only", async () => {
        const fetchMock = mockFetch();
        fetchMock.mockResolvedValueOnce(jsonResponse(200, { accessToken: "access-2", expiresIn: 3600 }));

        await expect(refreshAccessToken()).resolves.toBe(true);

        const [url, init] = fetchMock.mock.calls[0];
        expect(url).toBe("http://localhost:8080/api/v1/auth/refresh");
        expect(init?.method).toBe("POST");
        expect(init?.body).toBeUndefined();
        expect(init?.credentials).toBe("include");
        expect(new Headers(init?.headers).get("Content-Type")).toBe("application/json");
        expect(new Headers(init?.headers).get("Authorization")).toBeNull();
        expect(tokenManager.getAccessToken()).toBe("access-2");
        expect(localStorage.length).toBe(0);
    });

    it("resolves to false when there is no valid refresh cookie", async () => {
        tokenManager.setAccessToken("stale");
        const fetchMock = mockFetch();
        fetchMock.mockResolvedValueOnce(jsonResponse(404, null, { message: "Refresh token not found" }));

        await expect(refreshAccessToken()).resolves.toBe(false);
        expect(tokenManager.getAccessToken()).toBeNull();
    });
});
