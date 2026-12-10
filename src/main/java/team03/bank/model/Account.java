package team03.bank.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import team03.bank.exception.InsufficientFundsException;
import team03.bank.exception.InvalidTransactionException;

/** An in-memory account with synchronized balance changes. */
public final class Account {
    public enum Status { ACTIVE, FROZEN, CLOSED }

    private final String accountNumber;
    private final String owner;
    private BigDecimal balance;
    private Status status;

    public Account(String accountNumber, String owner, BigDecimal openingBalance) {
        this(accountNumber, owner, openingBalance, Status.ACTIVE);
    }

    public Account(String accountNumber, String owner, BigDecimal openingBalance, Status status) {
        this.accountNumber = requireText(accountNumber, "Account number");
        this.owner = requireText(owner, "Owner");
        this.status = Objects.requireNonNull(status, "Account status is required.");
        if (openingBalance == null || openingBalance.signum() < 0) {
            throw new IllegalArgumentException("Opening balance must be zero or greater.");
        }
        if (hasFractionalCent(openingBalance)) {
            throw new IllegalArgumentException("Opening balance cannot have more than two decimal places.");
        }
        this.balance = openingBalance.setScale(2, RoundingMode.UNNECESSARY);
    }

    public String getAccountNumber() { return accountNumber; }
    public String getOwner() { return owner; }
    public synchronized BigDecimal getBalance() { return balance; }
    public synchronized Status getStatus() { return status; }
    public synchronized void setStatus(Status status) {
        this.status = Objects.requireNonNull(status, "Account status is required.");
    }

    public synchronized void deposit(BigDecimal amount) throws InvalidTransactionException {
        validateAmount(amount);
        requireActive();
        balance = balance.add(amount).setScale(2, RoundingMode.UNNECESSARY);
    }

    public synchronized void withdraw(BigDecimal amount)
            throws InvalidTransactionException, InsufficientFundsException {
        validateAmount(amount);
        requireActive();
        if (balance.compareTo(amount) < 0) {
            throw new InsufficientFundsException("Insufficient funds in account " + accountNumber + ".");
        }
        balance = balance.subtract(amount).setScale(2, RoundingMode.UNNECESSARY);
    }

    private void validateAmount(BigDecimal amount) throws InvalidTransactionException {
        if (amount == null) throw new InvalidTransactionException("Amount is required.");
        if (amount.signum() <= 0) throw new InvalidTransactionException("Amount must be greater than zero.");
        if (hasFractionalCent(amount)) {
            throw new InvalidTransactionException("Amount cannot have more than two decimal places.");
        }
    }

    private void requireActive() throws InvalidTransactionException {
        if (status != Status.ACTIVE) {
            throw new InvalidTransactionException("Account " + accountNumber + " is not active.");
        }
    }

    private static boolean hasFractionalCent(BigDecimal amount) {
        return amount.stripTrailingZeros().scale() > 2;
    }

    private static String requireText(String value, String label) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(label + " is required.");
        return value.trim();
    }
}
