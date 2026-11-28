export interface RegisterRequest {
    firstName: string;
    lastName: string;
    username: string;
    email: string;
    password: string;
    phoneNumber?: string;
    birthDate: string;
}

export interface LoginRequest {
    username: string;
    password: string;
}

/** Login/refresh response body. The refresh token is not included: the API sets it as an HttpOnly cookie. */
export interface TokenResponse {
    accessToken: string;
    expiresIn: number;
}

export interface ChangePasswordRequest {
    currentPassword: string;
    newPassword: string;
}

export interface DeleteAccountRequest {
    password: string;
}
