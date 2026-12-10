# Concurrent Bank Transfer and Fraud Monitoring Simulator

Java 17+ team project for OOP, Swing/AWT, and concurrency practice.

## Current contribution: Member 1

The account and deposit/withdrawal foundation is under src/main/java/team03/bank:

- Account stores an account number, owner, balance, and status. It uses BigDecimal for money and synchronizes balance changes.
- Transaction stores the unique ID, type, amount, account numbers, timestamp, fraud review flag, and required lifecycle state.
- DepositWithdrawalService validates deposit and withdrawal requests, looks up accounts, and prevents a transaction ID from being submitted twice.
- InvalidTransactionException is checked. InsufficientFundsException and DuplicateTransactionException are unchecked.

Money amounts must be positive and may have up to two decimal places. Only active accounts can deposit or withdraw. Transfers are represented by Transaction but must be handled by the team's transfer service.

## Run the validation tests

From this repository folder in PowerShell, compile the project and dependency-free test runner:

    javac -d out src/main/java/team03/bank/exception/*.java src/main/java/team03/bank/model/*.java src/main/java/team03/bank/service/*.java tests/team03/bank/validation/ValidationTests.java
    java -cp out team03.bank.validation.ValidationTests

The validation runner covers deposits, withdrawals, malformed and non-positive amounts, missing and frozen accounts, insufficient funds, duplicate IDs, invalid account data, and simultaneous withdrawals.

## Remaining team integration

The project brief also calls for the transfer service and lock ordering, fraud monitor, Swing/AWT interface, statement generation, broader worker coordination, screenshots, and a complete TEST-RESULTS.md. Those components need to be integrated by the team.
