package io.github.bambino48.financecli.adapter.out.persistence;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;

public final class QueryJdbcStub implements InvocationHandler {
    private final List<Map<String, Object>> rows;
    private final SQLException failure;
    private int index = -1;
    private boolean duplicateQuery;

    private QueryJdbcStub(List<Map<String, Object>> rows, SQLException failure) {
        this.rows = rows;
        this.failure = failure;
    }

    @SafeVarargs
    public static DataSource returning(Map<String, Object>... rows) {
        return new QueryJdbcStub(List.of(rows), null).proxy(DataSource.class);
    }

    public static DataSource failing() {
        return new QueryJdbcStub(List.of(), new SQLException("synthetic query failure", "08006"))
                .proxy(DataSource.class);
    }

    @Override
    public Object invoke(Object proxy, Method method, Object[] arguments) throws Throwable {
        return switch (method.getName()) {
            case "getConnection" -> connection();
            case "prepareStatement" -> {
                duplicateQuery = ((String) arguments[0]).startsWith("SELECT 1 FROM effective_external_transactions");
                yield proxy(PreparedStatement.class);
            }
            case "executeQuery" -> {
                index = duplicateQuery ? rows.size() : -1;
                yield proxy(ResultSet.class);
            }
            case "executeUpdate" -> 1;
            case "next" -> ++index < rows.size();
            case "getString" -> value(arguments[0]);
            case "getBoolean" -> Boolean.TRUE.equals(value(arguments[0]));
            case "getInt" -> ((Number) value(arguments[0])).intValue();
            case "getLong" -> ((Number) value(arguments[0])).longValue();
            case "getObject", "getTimestamp", "getBigDecimal" -> value(arguments[0]);
            case "setObject", "setString", "setInt", "close" -> null;
            case "isWrapperFor" -> false;
            case "unwrap" -> throw new SQLException("not a wrapper");
            default -> defaultValue(method.getReturnType());
        };
    }

    private Connection connection() throws SQLException {
        if (failure != null) {
            throw failure;
        }
        return proxy(Connection.class);
    }

    private Object value(Object column) {
        return rows.get(index).get(column);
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
