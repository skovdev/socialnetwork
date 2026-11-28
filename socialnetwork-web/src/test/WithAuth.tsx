import type { ReactNode } from "react";

import { AuthContext } from "../auth/hooks/AuthContext";
import type { AuthContextValue } from "../auth/hooks/AuthContext";

/** Provides a fixed AuthContext value (see `fakeAuth`) to the components under test. */
export function WithAuth({ value, children }: { value: AuthContextValue; children: ReactNode }) {
    return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
