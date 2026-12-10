package team03.bank.exception;

/** Unchecked exception raised when a transaction ID is submitted more than once. */
public class DuplicateTransactionException extends RuntimeException {
    public DuplicateTransactionException(String message) { super(message); }
}
