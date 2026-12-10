package team03.bank.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import team03.bank.exception.DuplicateTransactionException;
import team03.bank.exception.InsufficientFundsException;
import team03.bank.exception.InvalidTransactionException;
import team03.bank.model.Account;
import team03.bank.model.Transaction;
import team03.bank.model.TransactionState;
import team03.bank.model.TransactionType;

/** Validates and applies deposit and withdrawal requests. */
public final class DepositWithdrawalService {
    private final Map<String, Account> accounts = new ConcurrentHashMap<>();
    private final Set<String> seenTransactionIds = ConcurrentHashMap.newKeySet();

    public void registerAccount(Account account) {
        if (account == null) throw new IllegalArgumentException("Account is required.");
        Account previous = accounts.putIfAbsent(account.getAccountNumber(), account);
        if (previous != null) {
            throw new IllegalArgumentException("Account number already exists: " + account.getAccountNumber() + ".");
        }
    }

    public Account findAccount(String accountNumber) {
        return accountNumber == null ? null : accounts.get(accountNumber.trim());
    }

    public List<Account> getAccounts() {
        return new ArrayList<>(accounts.values());
    }

    public void process(Transaction transaction) throws InvalidTransactionException {
        if (transaction == null) throw new InvalidTransactionException("Transaction request is required.");

        String id = transaction.getTransactionId();
        if (id == null || id.isBlank()) {
            rejectFromReceived(transaction, "Transaction ID is required.");
            throw new InvalidTransactionException("Transaction ID is required.");
        }
        if (!seenTransactionIds.add(id.trim())) {
            throw new DuplicateTransactionException("Transaction ID has already been submitted: " + id + ".");
        }

        transaction.transitionTo(TransactionState.VALIDATING);
        try {
            validateRequest(transaction);
            Account account = accounts.get(transaction.getAccountNumber().trim());
            if (account == null) {
                throw new InvalidTransactionException(
                        "Account not found: " + transaction.getAccountNumber().trim() + ".");
            }

            transaction.transitionTo(TransactionState.APPROVED);
            if (transaction.getType() == TransactionType.DEPOSIT) {
                account.deposit(transaction.getAmount());
            } else {
                account.withdraw(transaction.getAmount());
            }
            transaction.transitionTo(TransactionState.COMMITTED);
        } catch (InvalidTransactionException | InsufficientFundsException exception) {
            transaction.reject(exception.getMessage());
            throw exception;
        }
    }

    public static BigDecimal parseAmount(String text) throws InvalidTransactionException {
        if (text == null || text.isBlank()) throw new InvalidTransactionException("Amount is required.");
        try {
            return new BigDecimal(text.trim());
        } catch (NumberFormatException exception) {
            throw new InvalidTransactionException("Amount must be a valid number.");
        }
    }

    private static void validateRequest(Transaction transaction) throws InvalidTransactionException {
        if (transaction.getType() == null) throw new InvalidTransactionException("Transaction type is required.");
        if (transaction.getType() == TransactionType.TRANSFER) {
            throw new InvalidTransactionException("Transfers must be processed by the transfer service.");
        }
        if (transaction.getAmount() == null) throw new InvalidTransactionException("Amount is required.");
        if (transaction.getAmount().signum() <= 0) {
            throw new InvalidTransactionException("Amount must be greater than zero.");
        }
        if (transaction.getAmount().stripTrailingZeros().scale() > 2) {
            throw new InvalidTransactionException("Amount cannot have more than two decimal places.");
        }
        if (transaction.getAccountNumber() == null || transaction.getAccountNumber().isBlank()) {
            throw new InvalidTransactionException("Account number is required.");
        }
    }

    private static void rejectFromReceived(Transaction transaction, String reason) {
        if (transaction.getState() == TransactionState.RECEIVED) {
            transaction.transitionTo(TransactionState.VALIDATING);
            transaction.reject(reason);
        }
    }
}
