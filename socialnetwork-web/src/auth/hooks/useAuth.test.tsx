import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { AuthProvider } from "./useAuth";
import { useAuth } from "./AuthContext";
import { authApi } from "../api/authApi";

vi.mock("../api/authApi", () => ({
    authApi: { refresh: vi.fn(), login: vi.fn(), logout: vi.fn(), register: vi.fn() },
}));

function AuthState() {
    const { isAuthenticated, isInitializing, logout } = useAuth();
    if (isInitializing) return <p>initializing</p>;
    return (
        <>
            <p>{isAuthenticated ? "logged in" : "logged out"}</p>
            <button onClick={() => void logout()}>Log out</button>
        </>
    );
}

function renderProvider() {
    render(
        <AuthProvider>
            <AuthState />
        </AuthProvider>,
    );
}

describe("AuthProvider", () => {
    beforeEach(() => {
        Object.values(authApi).forEach((fn) => vi.mocked(fn).mockReset());
    });

    it("restores the session from the refresh cookie on startup", async () => {
        vi.mocked(authApi.refresh).mockResolvedValue(true);

        renderProvider();

        expect(screen.getByText("initializing")).toBeInTheDocument();
        expect(await screen.findByText("logged in")).toBeInTheDocument();
        expect(authApi.refresh).toHaveBeenCalledTimes(1);
    });

    it("starts logged out when there is no session to restore", async () => {
        vi.mocked(authApi.refresh).mockResolvedValue(false);

        renderProvider();

        expect(await screen.findByText("logged out")).toBeInTheDocument();
    });

    it("logs out through the API", async () => {
        vi.mocked(authApi.refresh).mockResolvedValue(true);
        vi.mocked(authApi.logout).mockResolvedValue();

        renderProvider();
        await userEvent.click(await screen.findByRole("button", { name: "Log out" }));

        expect(authApi.logout).toHaveBeenCalledTimes(1);
        expect(await screen.findByText("logged out")).toBeInTheDocument();
    });
});
