import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { describe, expect, it, vi } from "vitest";

import { LoginPage } from "./LoginPage";
import { ApiError } from "../../core/api/httpClient";
import { fakeAuth } from "../../test/auth";
import { WithAuth } from "../../test/WithAuth";

function renderLogin(auth = fakeAuth()) {
    render(
        <WithAuth value={auth}>
            <MemoryRouter initialEntries={["/login"]}>
                <Routes>
                    <Route path="/login" element={<LoginPage />} />
                    <Route path="/feed" element={<p>Feed page</p>} />
                </Routes>
            </MemoryRouter>
        </WithAuth>,
    );
    return auth;
}

async function submit(username: string, password: string) {
    const user = userEvent.setup();
    await user.type(screen.getByLabelText("Username"), username);
    await user.type(screen.getByLabelText("Password"), password);
    await user.click(screen.getByRole("button", { name: "Log in" }));
}

describe("LoginPage", () => {
    it("logs in with the entered credentials and goes to the feed", async () => {
        const auth = renderLogin();

        await submit("alice", "Secret1234");

        expect(auth.login).toHaveBeenCalledWith({ username: "alice", password: "Secret1234" });
        expect(await screen.findByText("Feed page")).toBeInTheDocument();
    });

    it("shows the backend's error message and stays on the page when login fails", async () => {
        renderLogin(fakeAuth({ login: vi.fn().mockRejectedValue(new ApiError("Bad credentials", 401, null, [])) }));

        await submit("alice", "wrong");

        expect(await screen.findByRole("alert")).toHaveTextContent("Bad credentials");
        expect(screen.queryByText("Feed page")).not.toBeInTheDocument();
        expect(screen.getByRole("button", { name: "Log in" })).toBeEnabled();
    });

    it("shows a generic message for unexpected errors", async () => {
        renderLogin(fakeAuth({ login: vi.fn().mockRejectedValue(new TypeError("Failed to fetch")) }));

        await submit("alice", "Secret1234");

        expect(await screen.findByRole("alert")).toHaveTextContent("Login failed");
    });
});
