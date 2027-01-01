package com.apexucl.db;

import java.sql.SQLException;

/**
 * Unchecked wrapper for database failures. The message is written for the
 * person using the app; the original SQLException is kept as the cause.
 */
public class DataAccessException extends RuntimeException {

    /** MySQL / MariaDB error codes the app explains in plain words. */
    private static final int ACCESS_DENIED = 1045;
    private static final int DUPLICATE_KEY = 1062;
    private static final int ROW_IS_REFERENCED = 1451;

    public DataAccessException(String action, SQLException cause) {
        super(explain(action, cause), cause);
    }

    public DataAccessException(String message, Throwable cause) {
        super(message + (cause == null ? "" : ": " + cause.getMessage()), cause);
    }

    public DataAccessException(String message) {
        super(message);
    }

    private static String explain(String action, SQLException e) {
        String state = e.getSQLState() == null ? "" : e.getSQLState();
        if (state.startsWith("08")) { // connection exception class
            return action + ": the MySQL server is not reachable. Start MySQL in the XAMPP Control Panel "
                    + "and check db.properties.";
        }
        return switch (e.getErrorCode()) {
            case ACCESS_DENIED -> action + ": MySQL refused the user name or password in db.properties.";
            case DUPLICATE_KEY -> action + ": a record with the same key already exists.";
            case ROW_IS_REFERENCED -> action + ": the record is still used elsewhere and cannot be deleted.";
            default -> action + ": " + e.getMessage();
        };
    }
}
