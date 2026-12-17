package io.github.bambino48.financecli.adapter.out.persistence;

import io.github.bambino48.financecli.adapter.out.persistence.exception.PersistenceAccessException;
import io.github.bambino48.financecli.application.port.out.RepositoryCreateResult;
import java.sql.SQLException;
import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;

final class PostgreSqlExceptionTranslator {
    private static final String UNIQUE_VIOLATION = "23505";

    private PostgreSqlExceptionTranslator() {}

    static RepositoryCreateResult creationFailure(
            SQLException exception, String identifierConstraint, String nameConstraint) {
        if (UNIQUE_VIOLATION.equals(exception.getSQLState()) && exception instanceof PSQLException postgresException) {
            ServerErrorMessage serverError = postgresException.getServerErrorMessage();
            String constraint = serverError == null ? null : serverError.getConstraint();
            if (identifierConstraint.equals(constraint)) {
                return RepositoryCreateResult.IDENTIFIER_CONFLICT;
            }
            if (nameConstraint.equals(constraint)) {
                return RepositoryCreateResult.NAME_CONFLICT;
            }
        }
        throw new PersistenceAccessException(exception);
    }

    static boolean isUniqueConstraint(SQLException exception, String expectedConstraint) {
        if (!UNIQUE_VIOLATION.equals(exception.getSQLState())
                || !(exception instanceof PSQLException postgresException)) {
            return false;
        }
        ServerErrorMessage serverError = postgresException.getServerErrorMessage();
        return serverError != null && expectedConstraint.equals(serverError.getConstraint());
    }
}
