package team03.bank.validation;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import team03.bank.exception.DuplicateTransactionException;
import team03.bank.exception.InsufficientFundsException;
import team03.bank.exception.InvalidTransactionException;
import team03.bank.model.Account;
import team03.bank.model.Transaction;
import team03.bank.model.TransactionState;
import team03.bank.service.DepositWithdrawalService;

/** Dependency-free validation tests that can run with a plain Java 17 JDK. */
public final class ValidationTests {
    private static int passed;
    private ValidationTests() { }

    public static void main(String[] args) throws Exception {
        run("valid deposit updates balance and commits", ValidationTests::validDeposit);
        run("valid withdrawal updates balance and commits", ValidationTests::validWithdrawal);
        run("zero and negative amounts are rejected without changing balance", ValidationTests::invalidAmounts);
        run("malformed amount text gives a specific error", ValidationTests::malformedAmountText);
        run("missing account is rejected without changing other accounts", ValidationTests::missingAccount);
        run("inactive account is rejected", ValidationTests::inactiveAccount);
        run("overdraft is rejected and balance is unchanged", ValidationTests::insufficientFunds);
        run("duplicate transaction ID cannot commit twice", ValidationTests::duplicateId);
        run("invalid opening account data is rejected", ValidationTests::invalidAccount);
        run("simultaneous withdrawals cannot overdraft", ValidationTests::simultaneousWithdrawals);
        System.out.println("Passed " + passed + " validation tests.");
    }

    private static void validDeposit() throws Exception {
        DepositWithdrawalService service = serviceWithAccount("A-1", "100.00");
        Transaction transaction = Transaction.deposit("D-1", "A-1", money("25.50"));
        service.process(transaction);
        equal(money("125.50"), service.findAccount("A-1").getBalance(), "deposit balance");
        equal(TransactionState.COMMITTED, transaction.getState(), "deposit state");
    }

    private static void validWithdrawal() throws Exception {
        DepositWithdrawalService service = serviceWithAccount("A-1", "100.00");
        Transaction transaction = Transaction.withdrawal("W-1", "A-1", money("35.25"));
        service.process(transaction);
        equal(money("64.75"), service.findAccount("A-1").getBalance(), "withdrawal balance");
        equal(TransactionState.COMMITTED, transaction.getState(), "withdrawal state");
    }

    private static void invalidAmounts() throws Exception {
        DepositWithdrawalService service = serviceWithAccount("A-1", "100.00");
        for (String value : List.of("0.00", "-1.00")) {
            Transaction transaction = Transaction.deposit("D-" + value, "A-1", money(value));
            InvalidTransactionException exception =
                    expect(InvalidTransactionException.class, () -> service.process(transaction));
            contains(exception.getMessage(), "greater than zero");
            equal(TransactionState.REJECTED, transaction.getState(), "rejected state");
        }
        equal(money("100.00"), service.findAccount("A-1").getBalance(), "unchanged balance");
    }

    private static void malformedAmountText() throws Exception {
        InvalidTransactionException exception = expect(InvalidTransactionException.class,
                () -> DepositWithdrawalService.parseAmount("not-a-number"));
        contains(exception.getMessage(), "valid number");
        expect(InvalidTransactionException.class, () -> DepositWithdrawalService.parseAmount(" "));
    }

    private static void missingAccount() throws Exception {
        DepositWithdrawalService service = serviceWithAccount("A-1", "100.00");
        Transaction transaction = Transaction.withdrawal("W-missing", "NO-SUCH-ACCOUNT", money("10.00"));
        expect(InvalidTransactionException.class, () -> service.process(transaction));
        equal(TransactionState.REJECTED, transaction.getState(), "missing-account state");
        equal(money("100.00"), service.findAccount("A-1").getBalance(), "unrelated account balance");
    }

    private static void inactiveAccount() throws Exception {
        DepositWithdrawalService service = new DepositWithdrawalService();
        service.registerAccount(new Account("A-1", "Ari", money("100.00"), Account.Status.FROZEN));
        Transaction transaction = Transaction.deposit("D-frozen", "A-1", money("5.00"));
        InvalidTransactionException exception =
                expect(InvalidTransactionException.class, () -> service.process(transaction));
        contains(exception.getMessage(), "not active");
        equal(money("100.00"), service.findAccount("A-1").getBalance(), "frozen account balance");
    }

    private static void insufficientFunds() throws Exception {
        DepositWithdrawalService service = serviceWithAccount("A-1", "20.00");
        Transaction transaction = Transaction.withdrawal("W-too-large", "A-1", money("20.01"));
        expect(InsufficientFundsException.class, () -> service.process(transaction));
        equal(money("20.00"), service.findAccount("A-1").getBalance(), "overdraft balance");
        equal(TransactionState.REJECTED, transaction.getState(), "overdraft state");
    }

    private static void duplicateId() throws Exception {
        DepositWithdrawalService service = serviceWithAccount("A-1", "100.00");
        service.process(Transaction.deposit("D-repeat", "A-1", money("10.00")));
        Transaction duplicate = Transaction.deposit("D-repeat", "A-1", money("10.00"));
        expect(DuplicateTransactionException.class, () -> service.process(duplicate));
        equal(money("110.00"), service.findAccount("A-1").getBalance(), "duplicate balance");
        equal(TransactionState.RECEIVED, duplicate.getState(), "duplicate request state");
    }

    private static void invalidAccount() throws Exception {
        expect(IllegalArgumentException.class, () -> new Account("", "Ari", money("1.00")));
        expect(IllegalArgumentException.class, () -> new Account("A-1", "Ari", money("-1.00")));
    }

    private static void simultaneousWithdrawals() throws Exception {
        DepositWithdrawalService service = serviceWithAccount("A-1", "100.00");
        int requestCount = 8;
        CountDownLatch ready = new CountDownLatch(requestCount);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService workers = Executors.newFixedThreadPool(requestCount);
        List<Future<Boolean>> results = new ArrayList<>();
        try {
            for (int i = 0; i < requestCount; i++) {
                final int requestNumber = i;
                results.add(workers.submit(() -> {
                    ready.countDown();
                    start.await();
                    try {
                        service.process(Transaction.withdrawal(
                                "W-concurrent-" + requestNumber, "A-1", money("30.00")));
                        return true;
                    } catch (InsufficientFundsException exception) {
                        return false;
                    }
                }));
            }
            ready.await();
            start.countDown();
            int committed = 0;
            for (Future<Boolean> result : results) {
                if (result.get()) committed++;
            }
            equal(3, committed, "number of committed withdrawals");
            equal(money("10.00"), service.findAccount("A-1").getBalance(), "concurrent final balance");
        } finally {
            workers.shutdownNow();
        }
    }

    private static DepositWithdrawalService serviceWithAccount(String number, String balance) {
        DepositWithdrawalService service = new DepositWithdrawalService();
        service.registerAccount(new Account(number, "Ari", money(balance)));
        return service;
    }

    private static BigDecimal money(String value) { return new BigDecimal(value); }

    private static void run(String name, ThrowingAction action) throws Exception {
        action.run();
        passed++;
        System.out.println("PASS: " + name);
    }

    private static <T extends Throwable> T expect(Class<T> type, ThrowingAction action) throws Exception {
        try {
            action.run();
        } catch (Throwable thrown) {
            if (type.isInstance(thrown)) return type.cast(thrown);
            throw new AssertionError("Expected " + type.getSimpleName()
                    + " but got " + thrown.getClass().getSimpleName(), thrown);
        }
        throw new AssertionError("Expected " + type.getSimpleName() + " but nothing was thrown.");
    }

    private static void equal(Object expected, Object actual, String label) {
        if (!expected.equals(actual)) {
            throw new AssertionError(label + ": expected " + expected + " but got " + actual + ".");
        }
    }

    private static void contains(String actual, String expectedText) {
        if (actual == null || !actual.contains(expectedText)) {
            throw new AssertionError("Expected message to contain '" + expectedText + "' but got '" + actual + "'.");
        }
    }

    @FunctionalInterface
    private interface ThrowingAction {
        void run() throws Exception;
    }
}
