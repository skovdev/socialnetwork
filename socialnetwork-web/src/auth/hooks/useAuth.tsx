import { useEffect, useState } from "react";
import type { ReactNode } from "react";

import { authApi } from "../api/authApi";
import { AuthContext } from "./AuthContext";
import type { LoginRequest, RegisterRequest } from "../types";

export function AuthProvider({ children }: { children: ReactNode }) {
    const [isAuthenticated, setIsAuthenticated] = useState(false);
    const [isInitializing, setIsInitializing] = useState(true);

    useEffect(() => {
        let cancelled = false;

        // JavaScript cannot see the HttpOnly refresh cookie, so always ask the API whether a session exists.
        async function bootstrap() {
            const restored = await authApi.refresh();
            if (!cancelled) {
                setIsAuthenticated(restored);
                setIsInitializing(false);
            }
        }

        void bootstrap();
        return () => {
            cancelled = true;
        };
    }, []);

    async function login(request: LoginRequest) {
        await authApi.login(request);
        setIsAuthenticated(true);
    }

    async function register(request: RegisterRequest) {
        await authApi.register(request);
    }

    async function logout() {
        await authApi.logout();
        setIsAuthenticated(false);
    }

    return (
        <AuthContext.Provider value={{ isAuthenticated, isInitializing, login, register, logout }}>
            {children}
        </AuthContext.Provider>
    );
}
