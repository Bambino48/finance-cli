package io.github.bambino48.financecli.adapter.out.persistence;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.Optional;
import javax.sql.DataSource;
import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;

final class FinancialJdbcStub implements InvocationHandler {
    private final Deque<Optional<Long>> versions;
    private final int updateCount;
    private final String duplicateConstraint;
    private final boolean fail;
    private String sql;
    private Long currentVersion;
    private boolean rowRead;

    private FinancialJdbcStub(Long[] versions, int updateCount, String duplicateConstraint, boolean fail) {
        this.versions = new ArrayDeque<>();
        Arrays.stream(versions).map(Optional::ofNullable).forEach(this.versions::addLast);
        this.updateCount = updateCount;
        this.duplicateConstraint = duplicateConstraint;
        this.fail = fail;
    }

    static DataSource withVersions(Long... versions) {
        return create(versions, 1, null, false);
    }

    static DataSource withUpdateCount(int updateCount, Long... versions) {
        return create(versions, updateCount, null, false);
    }

    static DataSource withDuplicate(String constraint, Long... versions) {
        return create(versions, 1, constraint, false);
    }

    static DataSource failing() {
        return create(new Long[] {0L}, 1, null, true);
    }

    private static DataSource create(Long[] versions, int updateCount, String constraint, boolean fail) {
        FinancialJdbcStub handler = new FinancialJdbcStub(versions, updateCount, constraint, fail);
        return handler.proxy(DataSource.class);
    }

    @Override
    public Object invoke(Object proxy, Method method, Object[] arguments) throws Throwable {
        return switch (method.getName()) {
            case "getConnection" -> proxy(Connection.class);
            case "prepareStatement" -> prepare((String) arguments[0]);
            case "executeQuery" -> executeQuery();
            case "executeUpdate" -> executeUpdate();
            case "next" -> next();
            case "getLong" -> currentVersion;
            case "setAutoCommit",
                    "setObject",
                    "setLong",
                    "setString",
                    "setInt",
                    "setTimestamp",
                    "setNull",
                    "commit",
                    "rollback",
                    "close" -> null;
            case "isWrapperFor" -> false;
            case "unwrap" -> throw new SQLException("not a wrapper");
            default -> defaultValue(method.getReturnType());
        };
    }

    private PreparedStatement prepare(String statementSql) throws SQLException {
        if (fail) {
            throw new SQLException("synthetic failure", "08006");
        }
        sql = statementSql;
        return proxy(PreparedStatement.class);
    }

    private ResultSet executeQuery() {
        currentVersion = versions.isEmpty() ? null : versions.removeFirst().orElse(null);
        rowRead = false;
        return proxy(ResultSet.class);
    }

    private int executeUpdate() throws SQLException {
        if (duplicateConstraint != null && sql.stripLeading().startsWith("INSERT")) {
            String fields = "SERROR\0C23505\0n" + duplicateConstraint + "\0Msynthetic conflict\0\0";
            throw new PSQLException(new ServerErrorMessage(fields));
        }
        return sql.stripLeading().startsWith("UPDATE") ? updateCount : 1;
    }

    private boolean next() {
        if (rowRead || currentVersion == null) {
            return false;
        }
        rowRead = true;
        return true;
    }

    private <T> T proxy(Class<T> type) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, this));
    }

    private static Object defaultValue(Class<?> type) {
        if (type == boolean.class) {
            return false;
        }
        if (type == int.class) {
            return 0;
        }
        if (type == long.class) {
            return 0L;
        }
        return null;
    }
}
