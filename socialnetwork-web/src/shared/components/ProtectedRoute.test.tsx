import { render, screen } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { describe, expect, it } from "vitest";

import { ProtectedRoute } from "./ProtectedRoute";
import { fakeAuth } from "../../test/auth";
import { WithAuth } from "../../test/WithAuth";
import type { AuthContextValue } from "../../auth/hooks/AuthContext";

function renderProtected(auth: AuthContextValue) {
    render(
        <WithAuth value={auth}>
            <MemoryRouter initialEntries={["/feed"]}>
                <Routes>
                    <Route
                        path="/feed"
                        element={
                            <ProtectedRoute>
                                <p>Secret feed</p>
                            </ProtectedRoute>
                        }
                    />
                    <Route path="/login" element={<p>Login page</p>} />
                </Routes>
            </MemoryRouter>
        </WithAuth>,
    );
}

describe("ProtectedRoute", () => {
    it("shows a loading state while the session is being restored", () => {
        renderProtected(fakeAuth({ isInitializing: true }));

        expect(screen.getByText("Loading…")).toBeInTheDocument();
        expect(screen.queryByText("Secret feed")).not.toBeInTheDocument();
    });

    it("redirects to login when not authenticated", () => {
        renderProtected(fakeAuth({ isAuthenticated: false }));

        expect(screen.getByText("Login page")).toBeInTheDocument();
    });

    it("renders the page when authenticated", () => {
        renderProtected(fakeAuth({ isAuthenticated: true }));

        expect(screen.getByText("Secret feed")).toBeInTheDocument();
    });
});
