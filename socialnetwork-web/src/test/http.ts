import { vi } from "vitest";

/** Builds a `fetch` Response carrying the backend's standard JSON envelope. */
export function jsonResponse(status: number, data: unknown, extra: Record<string, unknown> = {}): Response {
    const body = {
        timestamp: "2026-01-01T00:00:00Z",
        status,
        message: status < 400 ? "OK" : "Request failed",
        errorCode: null,
        data,
        errors: [],
        ...extra,
    };
    return new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });
}

/** Replaces the global `fetch` with a mock and returns it. Restored after each test by the setup file. */
export function mockFetch() {
    const fetchMock = vi.fn<typeof fetch>();
    vi.stubGlobal("fetch", fetchMock);
    return fetchMock;
}

/** Returns the Authorization header sent with the n-th fetch call. */
export function authHeaderOf(fetchMock: ReturnType<typeof mockFetch>, call: number): string | undefined {
    const init = fetchMock.mock.calls[call]?.[1];
    return (init?.headers as Record<string, string> | undefined)?.Authorization;
}
