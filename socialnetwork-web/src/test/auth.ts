import { vi } from "vitest";

import type { AuthContextValue } from "../auth/hooks/AuthContext";

/** An AuthContext value with every action mocked; override what a test cares about. */
export function fakeAuth(overrides: Partial<AuthContextValue> = {}): AuthContextValue {
    return {
        isAuthenticated: false,
        isInitializing: false,
        login: vi.fn().mockResolvedValue(undefined),
        register: vi.fn().mockResolvedValue(undefined),
        logout: vi.fn().mockResolvedValue(undefined),
        ...overrides,
    };
}
