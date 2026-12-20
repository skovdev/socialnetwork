package local.socialnetwork.shared.transaction;

import lombok.extern.slf4j.Slf4j;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Runs an action once the surrounding transaction has committed, so side effects such as cache and timeline
 * updates never describe data that is later rolled back or not yet visible to other connections.
 */
@Slf4j
public final class AfterCommit {

    private AfterCommit() {
    }

    /**
     * Runs {@code action} after the current transaction commits, or immediately when no transaction
     * synchronization is active. The action is skipped if the transaction rolls back. A failure in the action
     * is logged and never propagated: the transaction has already committed.
     */
    public static void run(Runnable action) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            runSafely(action);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                runSafely(action);
            }
        });
    }

    private static void runSafely(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException e) {
            log.warn("After-commit action failed: {}", e.getMessage(), e);
        }
    }
}
