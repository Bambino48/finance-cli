package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.adapter.out.persistence.exception.PersistenceAccessException;
import io.github.bambino48.financecli.application.exception.AccountAlreadyExistsException;
import io.github.bambino48.financecli.application.exception.AccountNotFoundException;
import io.github.bambino48.financecli.application.exception.CategoryAlreadyExistsException;
import io.github.bambino48.financecli.application.exception.CategoryNotFoundException;
import io.github.bambino48.financecli.application.exception.FinancialCommitConflictException;
import io.github.bambino48.financecli.application.exception.InvalidDateRangeException;
import io.github.bambino48.financecli.bootstrap.PostgreSqlComposition.ConfigurationException;
import io.github.bambino48.financecli.domain.model.exception.CurrencyMismatchException;
import io.github.bambino48.financecli.domain.model.exception.InsufficientFundsException;
import io.github.bambino48.financecli.domain.model.exception.SameAccountTransferException;
import picocli.CommandLine;

/** Stable CLI exit codes and messages safe to display on stderr. */
final class CliErrors {
    private static final int REJECTED = 1;
    private static final int INVALID_INPUT = 2;
    private static final int TECHNICAL_FAILURE = 3;
    private static final String INVALID_ARGUMENTS = "Invalid arguments. Use --help for usage.";

    private CliErrors() {}

    static CommandLine configure(CommandLine command) {
        return command.setParameterExceptionHandler(
                        (exception, arguments) -> report(command, INVALID_ARGUMENTS, INVALID_INPUT))
                .setExecutionExceptionHandler((exception, failedCommand, result) -> handle(command, exception));
    }

    private static int handle(CommandLine command, Exception exception) {
        return switch (exception) {
            case AccountNotFoundException ignored -> report(command, "Account not found.", REJECTED);
            case CategoryNotFoundException ignored -> report(command, "Category not found for this kind.", REJECTED);
            case AccountAlreadyExistsException ignored ->
                report(command, "An account with that name already exists.", REJECTED);
            case CategoryAlreadyExistsException ignored ->
                report(command, "A category with that name already exists for this type.", REJECTED);
            case InsufficientFundsException ignored -> report(command, "Insufficient funds.", REJECTED);
            case FinancialCommitConflictException ignored ->
                report(command, "An account changed concurrently. Review its state and retry.", REJECTED);
            case CurrencyMismatchException ignored ->
                report(command, "Currency must match the selected account or accounts.", INVALID_INPUT);
            case SameAccountTransferException ignored ->
                report(command, "Source and destination must be different accounts.", INVALID_INPUT);
            case InvalidDateRangeException ignored ->
                report(command, "The start date must not be after the end date.", INVALID_INPUT);
            case InputException input -> report(command, input.getMessage(), INVALID_INPUT);
            case OperationRejectedException rejected -> report(command, rejected.getMessage(), REJECTED);
            case IllegalArgumentException ignored -> report(command, INVALID_ARGUMENTS, INVALID_INPUT);
            case ConfigurationException ignored ->
                report(
                        command,
                        "Configure FINANCECLI_DB_NAME, FINANCECLI_DB_USER, and FINANCECLI_DB_PASSWORD. "
                                + "FINANCECLI_DB_PORT is optional and must be between 1 and 65535.",
                        TECHNICAL_FAILURE);
            case PersistenceAccessException ignored ->
                report(
                        command,
                        "Storage operation failed. Check the local PostgreSQL connection and schema.",
                        TECHNICAL_FAILURE);
            case RestoreException ignored ->
                report(
                        command,
                        "Encrypted restoration failed. Check the recovery database and tools.",
                        TECHNICAL_FAILURE);
            case BackupVerificationException ignored ->
                report(
                        command,
                        "Could not verify the backup. Check the input, tools and recovery key.",
                        TECHNICAL_FAILURE);
            case BackupException ignored ->
                report(
                        command,
                        "Encrypted backup failed. Check the tools, database, recipient and output directory.",
                        TECHNICAL_FAILURE);
            case ExportException ignored ->
                report(command, "Could not create the private export file.", TECHNICAL_FAILURE);
            case MigrationException ignored ->
                report(
                        command,
                        "Database initialization failed. Check PostgreSQL access and migration history.",
                        TECHNICAL_FAILURE);
            default -> report(command, "The command failed unexpectedly.", TECHNICAL_FAILURE);
        };
    }

    private static int report(CommandLine command, String message, int code) {
        command.getErr().println(message);
        return code;
    }

    static final class RestoreException extends RuntimeException {}

    static final class BackupVerificationException extends RuntimeException {}

    static final class BackupException extends RuntimeException {}

    static final class ExportException extends RuntimeException {}

    static final class MigrationException extends RuntimeException {}

    static final class OperationRejectedException extends RuntimeException {
        OperationRejectedException(String message) {
            super(message);
        }
    }

    /** Only pass fixed CLI messages to this exception. */
    static final class InputException extends RuntimeException {
        InputException(String message) {
            super(message);
        }
    }
}
