import { describe, expect, it } from "vitest";

import { authApi } from "./authApi";
import { jsonResponse, mockFetch } from "../../test/http";

describe("authApi.verify", () => {
    it("POSTs the token in the request body, never in the URL", async () => {
        const fetchMock = mockFetch();
        fetchMock.mockResolvedValueOnce(jsonResponse(200, null));

        await authApi.verify("abc+123/=");

        const [url, init] = fetchMock.mock.calls[0];
        expect(url).toBe("http://localhost:8080/api/v1/auth/verify");
        expect(init?.method).toBe("POST");
        expect(JSON.parse(String(init?.body))).toEqual({ token: "abc+123/=" });
        expect(new Headers(init?.headers).get("Authorization")).toBeNull();
    });
});
