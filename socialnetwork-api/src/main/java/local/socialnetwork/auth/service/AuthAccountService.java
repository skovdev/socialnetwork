package local.socialnetwork.auth.service;

import local.socialnetwork.auth.dto.http.request.DeleteAccountRequest;
import local.socialnetwork.auth.dto.http.request.ChangePasswordRequest;

import local.socialnetwork.auth.entity.AuthUser;

import java.util.UUID;

/**
 * Operations on an existing account: lookup by ID (for other features that need to link records
 * to an account), password change and deletion.
 */
public interface AuthAccountService {
    AuthUser getAuthUser(UUID userId);
    void changePassword(UUID userId, ChangePasswordRequest request);
    void deleteAccount(UUID userId, DeleteAccountRequest request);
}
