package io.github.bambino48.financecli.adapter.out.persistence;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.sql.SQLException;
import java.util.Map;

final class JdbcHandler implements InvocationHandler {
    private final Map<String, Object> row;
    private final SQLException failure;
    private final boolean failImmediately;
    private final Object child;
    private boolean read;

    JdbcHandler(Map<String, Object> row, SQLException failure, boolean failImmediately) {
        this(row, failure, failImmediately, null);
    }

    JdbcHandler(Map<String, Object> row, SQLException failure, boolean failImmediately, Object child) {
        this.row = row;
        this.failure = failure;
        this.failImmediately = failImmediately;
        this.child = child;
    }

    @Override
    public Object invoke(Object proxy, Method method, Object[] arguments) throws Throwable {
        String name = method.getName();
        if (failImmediately && (name.equals("getConnection") || name.equals("prepareStatement"))) {
            throw failure;
        }
        return switch (name) {
            case "getConnection", "prepareStatement", "executeQuery" -> child;
            case "executeUpdate" -> executeUpdate();
            case "next" -> next();
            case "getString" -> String.valueOf(row.get((String) arguments[0]));
            case "getInt" -> ((Number) row.get((String) arguments[0])).intValue();
            case "getLong" -> ((Number) row.get((String) arguments[0])).longValue();
            case "close", "setObject", "setString", "setInt", "setLong" -> null;
            case "isWrapperFor" -> false;
            case "unwrap" -> throw new SQLException("not a wrapper");
            default -> defaultValue(method.getReturnType());
        };
    }

    private int executeUpdate() throws SQLException {
        if (failure != null) {
            throw failure;
        }
        return 1;
    }

    private boolean next() {
        if (read || row.isEmpty()) {
            return false;
        }
        read = true;
        return true;
    }

    private static Object defaultValue(Class<?> type) {
        if (!type.isPrimitive()) {
            return null;
        }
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
