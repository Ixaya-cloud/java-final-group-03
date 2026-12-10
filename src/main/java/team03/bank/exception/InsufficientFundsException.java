package team03.bank.exception;

/** Unchecked exception raised when an account cannot cover a withdrawal. */
public class InsufficientFundsException extends RuntimeException {
    public InsufficientFundsException(String message) { super(message); }
}
