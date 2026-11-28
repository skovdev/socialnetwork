import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { PostList } from "./PostList";
import { postApi } from "../api/postApi";
import type { Post, PostPage } from "../types";
import { ApiError } from "../../core/api/httpClient";

vi.mock("../api/postApi", () => ({
    postApi: {
        getFeed: vi.fn(),
        getFollowingFeed: vi.fn(),
        getPostsByUsername: vi.fn(),
        createPost: vi.fn(),
    },
}));

function post(id: string, content: string): Post {
    return {
        id,
        author: { username: "alice", displayName: "Alice Smith", avatarUrl: null },
        content,
        createdAt: "2026-01-01T10:00:00Z",
        updatedAt: null,
        likeCount: 0,
        likedByCurrentUser: false,
    };
}

function page(posts: Post[], hasNext = false, number = 0): PostPage {
    return { content: posts, page: { hasNext, number, size: 20 } };
}

function renderList(props: Partial<Parameters<typeof PostList>[0]> = {}) {
    render(
        <MemoryRouter>
            <PostList currentUser={null} showComposer={false} {...props} />
        </MemoryRouter>,
    );
}

describe("PostList", () => {
    beforeEach(() => {
        Object.values(postApi).forEach((fn) => vi.mocked(fn).mockReset());
    });

    it("loads and shows the global feed by default", async () => {
        vi.mocked(postApi.getFeed).mockResolvedValue(page([post("1", "Hello world"), post("2", "Second post")]));

        renderList();

        expect(await screen.findByText("Hello world")).toBeInTheDocument();
        expect(screen.getByText("Second post")).toBeInTheDocument();
        expect(postApi.getFeed).toHaveBeenCalledWith(0);
    });

    it("loads the following feed in following mode, and a user's posts when a username is given", async () => {
        vi.mocked(postApi.getFollowingFeed).mockResolvedValue(page([post("1", "From someone I follow")]));
        vi.mocked(postApi.getPostsByUsername).mockResolvedValue(page([post("2", "Alice's post")]));

        renderList({ mode: "following" });
        expect(await screen.findByText("From someone I follow")).toBeInTheDocument();

        renderList({ username: "alice" });
        expect(await screen.findByText("Alice's post")).toBeInTheDocument();
        expect(postApi.getPostsByUsername).toHaveBeenCalledWith("alice", 0);
    });

    it("shows the empty message when there are no posts", async () => {
        vi.mocked(postApi.getFeed).mockResolvedValue(page([]));

        renderList({ emptyMessage: "Nothing here yet." });

        expect(await screen.findByText("Nothing here yet.")).toBeInTheDocument();
    });

    it("appends the next page when 'Load more' is clicked", async () => {
        vi.mocked(postApi.getFeed)
            .mockResolvedValueOnce(page([post("1", "Page one")], true, 0))
            .mockResolvedValueOnce(page([post("2", "Page two")], false, 1));

        renderList();
        await userEvent.click(await screen.findByRole("button", { name: "Load more posts" }));

        expect(await screen.findByText("Page two")).toBeInTheDocument();
        expect(screen.getByText("Page one")).toBeInTheDocument();
        expect(postApi.getFeed).toHaveBeenLastCalledWith(1);
        expect(screen.queryByRole("button", { name: "Load more posts" })).not.toBeInTheDocument();
    });

    it("shows the error when the feed fails to load", async () => {
        vi.mocked(postApi.getFeed).mockRejectedValue(new ApiError("Service unavailable", 503, null, []));

        renderList();

        expect(await screen.findByRole("alert")).toHaveTextContent("Service unavailable");
    });
});
