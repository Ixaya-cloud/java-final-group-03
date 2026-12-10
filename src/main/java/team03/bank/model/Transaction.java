package team03.bank.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

/** Request details and lifecycle state for one bank transaction. */
public final class Transaction {
    private final String transactionId;
    private final TransactionType type;
    private final String sourceAccountNumber;
    private final String destinationAccountNumber;
    private final BigDecimal amount;
    private final Instant timestamp;
    private TransactionState state = TransactionState.RECEIVED;
    private boolean flaggedForReview;
    private String rejectionReason;

    public Transaction(String transactionId, TransactionType type, String sourceAccountNumber,
            String destinationAccountNumber, BigDecimal amount, Instant timestamp) {
        this.transactionId = transactionId;
        this.type = type;
        this.sourceAccountNumber = sourceAccountNumber;
        this.destinationAccountNumber = destinationAccountNumber;
        this.amount = amount;
        this.timestamp = timestamp;
    }

    public static Transaction deposit(String id, String account, BigDecimal amount) {
        return new Transaction(id, TransactionType.DEPOSIT, null, account, amount, Instant.now());
    }

    public static Transaction withdrawal(String id, String account, BigDecimal amount) {
        return new Transaction(id, TransactionType.WITHDRAWAL, account, null, amount, Instant.now());
    }

    public static Transaction transfer(String id, String source, String destination, BigDecimal amount) {
        return new Transaction(id, TransactionType.TRANSFER, source, destination, amount, Instant.now());
    }

    public String getTransactionId() { return transactionId; }
    public TransactionType getType() { return type; }
    public String getSourceAccountNumber() { return sourceAccountNumber; }
    public String getDestinationAccountNumber() { return destinationAccountNumber; }
    public String getAccountNumber() {
        return type == TransactionType.DEPOSIT ? destinationAccountNumber : sourceAccountNumber;
    }
    public BigDecimal getAmount() { return amount; }
    public Instant getTimestamp() { return timestamp; }
    public synchronized TransactionState getState() { return state; }
    public synchronized boolean isFlaggedForReview() { return flaggedForReview; }
    public synchronized String getRejectionReason() { return rejectionReason; }
    public synchronized void flagForReview() { flaggedForReview = true; }

    public synchronized void transitionTo(TransactionState next) {
        Objects.requireNonNull(next, "Next transaction state is required.");
        if (!isAllowedTransition(state, next)) {
            throw new IllegalStateException("Cannot change transaction state from " + state + " to " + next + ".");
        }
        state = next;
    }

    public synchronized void reject(String reason) {
        if (reason == null || reason.isBlank()) throw new IllegalArgumentException("A rejection reason is required.");
        transitionTo(TransactionState.REJECTED);
        rejectionReason = reason;
    }

    private static boolean isAllowedTransition(TransactionState current, TransactionState next) {
        return switch (current) {
            case RECEIVED -> next == TransactionState.VALIDATING || next == TransactionState.CANCELLED;
            case VALIDATING -> next == TransactionState.APPROVED
                    || next == TransactionState.REJECTED || next == TransactionState.CANCELLED;
            case APPROVED -> next == TransactionState.COMMITTED
                    || next == TransactionState.REJECTED || next == TransactionState.CANCELLED;
            case COMMITTED, REJECTED, CANCELLED -> false;
        };
    }
}
