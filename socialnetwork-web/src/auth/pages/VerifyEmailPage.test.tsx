import { StrictMode } from "react";
import { render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { VerifyEmailPage } from "./VerifyEmailPage";
import { authApi } from "../api/authApi";
import { ApiError } from "../../core/api/httpClient";

vi.mock("../api/authApi", () => ({ authApi: { verify: vi.fn() } }));

function renderAt(url: string) {
    // StrictMode (as in main.tsx) runs effects twice in development, which is what a single-use token must survive.
    render(
        <StrictMode>
            <MemoryRouter initialEntries={[url]}>
                <VerifyEmailPage />
            </MemoryRouter>
        </StrictMode>,
    );
}

describe("VerifyEmailPage", () => {
    beforeEach(() => {
        vi.mocked(authApi.verify).mockReset();
    });

    it("verifies the token from the link and confirms success", async () => {
        vi.mocked(authApi.verify).mockResolvedValue();

        renderAt("/verify?token=abc123");

        expect(await screen.findByRole("heading", { name: "Email verified" })).toBeInTheDocument();
        expect(authApi.verify).toHaveBeenCalledTimes(1);
        expect(authApi.verify).toHaveBeenCalledWith("abc123");
        expect(screen.getByRole("link", { name: "Log in" })).toHaveAttribute("href", "/login");
    });

    it("shows the backend's reason when verification fails", async () => {
        vi.mocked(authApi.verify).mockRejectedValue(new ApiError("Verification token has expired", 400, null, []));

        renderAt("/verify?token=abc123");

        expect(await screen.findByRole("alert")).toHaveTextContent("Verification token has expired");
    });

    it("reports a missing token without calling the API", async () => {
        renderAt("/verify");

        expect(await screen.findByRole("alert")).toHaveTextContent("Missing verification token");
        expect(authApi.verify).not.toHaveBeenCalled();
    });
});
