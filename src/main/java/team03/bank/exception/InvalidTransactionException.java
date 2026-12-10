package team03.bank.exception;

/** Checked exception for malformed requests and failed business validation. */
public class InvalidTransactionException extends Exception {
    public InvalidTransactionException(String message) { super(message); }
}
