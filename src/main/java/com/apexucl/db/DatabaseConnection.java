package com.apexucl.db;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Singleton (GoF) that owns the single JDBC connection of the desktop app,
 * creates the schema on first run and runs units of work in a transaction.
 */
public final class DatabaseConnection {

    /** A piece of JDBC work run inside a transaction. */
    @FunctionalInterface
    public interface SqlWork<T> {
        T run(Connection connection) throws SQLException;
    }

    private static DatabaseConnection instance;

    private final String url;
    private final String user;
    private final String password;
    private Connection connection;

    private DatabaseConnection() {
        Properties props = loadProperties();
        this.url = props.getProperty("db.url");
        this.user = props.getProperty("db.user", "root");
        this.password = props.getProperty("db.password", "");
    }

    public static synchronized DatabaseConnection getInstance() {
        if (instance == null) {
            instance = new DatabaseConnection();
        }
        return instance;
    }

    /** Reads db.properties from the classpath, then from the working folder if one is there. */
    private static Properties loadProperties() {
        Properties props = new Properties();
        try (InputStream in = DatabaseConnection.class.getResourceAsStream("/db/db.properties")) {
            if (in != null) {
                props.load(in);
            }
        } catch (IOException e) {
            throw new DataAccessException("Could not read db/db.properties", e);
        }
        Path local = Path.of("db.properties");
        if (Files.isRegularFile(local)) {
            try (Reader reader = Files.newBufferedReader(local, StandardCharsets.UTF_8)) {
                props.load(reader);
            } catch (IOException e) {
                throw new DataAccessException("Could not read " + local.toAbsolutePath(), e);
            }
        }
        for (String key : List.of("db.url", "db.user", "db.password")) {
            String override = System.getProperty("apexucl." + key);
            if (override != null) {
                props.setProperty(key, override);
            }
        }
        if (props.getProperty("db.url") == null) {
            throw new DataAccessException("db.url is missing from db.properties.");
        }
        return props;
    }

    /** Returns the open connection, reconnecting if MySQL dropped it. */
    public synchronized Connection getConnection() {
        try {
            if (connection == null || connection.isClosed() || !connection.isValid(2)) {
                connection = DriverManager.getConnection(url, user, password);
                connection.setAutoCommit(true);
            }
            return connection;
        } catch (SQLException e) {
            throw new DataAccessException("Connecting to the ApexUCL database", e);
        }
    }

    /** Creates any missing tables and inserts the reference data (idempotent). */
    public void initialiseSchema() {
        runScript("/db/schema.sql");
        runScript("/db/seed.sql");
    }

    /** Runs the work as one transaction: COMMIT on success, ROLLBACK on any error. */
    public synchronized <T> T inTransaction(String action, SqlWork<T> work) {
        Connection c = getConnection();
        try {
            c.setAutoCommit(false);
            T result = work.run(c);
            c.commit();
            return result;
        } catch (DataAccessException e) {
            rollback(c, e);
            throw e;
        } catch (SQLException e) {
            rollback(c, e);
            throw new DataAccessException(action, e);
        } catch (RuntimeException e) {
            rollback(c, e);
            throw e; // a business rule failed half-way: nothing is saved
        } finally {
            try {
                c.setAutoCommit(true);
            } catch (SQLException ignored) {
                // the connection is re-validated on the next call
            }
        }
    }

    private static void rollback(Connection c, Exception cause) {
        try {
            c.rollback();
        } catch (SQLException rollbackError) {
            cause.addSuppressed(rollbackError);
        }
    }

    /** Runs a statement-level query outside an explicit transaction. */
    public synchronized <T> T query(String action, SqlWork<T> work) {
        try {
            return work.run(getConnection());
        } catch (SQLException e) {
            throw new DataAccessException(action, e);
        }
    }

    private void runScript(String resource) {
        List<String> statements = readStatements(resource);
        inTransaction("Running " + resource, c -> {
            try (Statement st = c.createStatement()) {
                for (String sql : statements) {
                    st.execute(sql);
                }
            }
            return null;
        });
    }

    /** Splits a script into statements, skipping "--" comment lines. */
    static List<String> readStatements(String resource) {
        String text;
        try (InputStream in = DatabaseConnection.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new DataAccessException("Missing SQL script " + resource);
            }
            text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new DataAccessException("Reading " + resource, e);
        }
        StringBuilder clean = new StringBuilder();
        for (String line : text.split("\\R")) {
            if (!line.trim().startsWith("--")) {
                clean.append(line).append('\n');
            }
        }
        List<String> statements = new ArrayList<>();
        for (String part : clean.toString().split(";\\s*\\n")) {
            String sql = part.trim();
            if (sql.endsWith(";")) {
                sql = sql.substring(0, sql.length() - 1);
            }
            if (!sql.isEmpty()) {
                statements.add(sql);
            }
        }
        return statements;
    }

    /** Where the app is connecting, without the password (shown on the login screen). */
    public String describeTarget() {
        String shown = url.contains("?") ? url.substring(0, url.indexOf('?')) : url;
        return shown.replace("jdbc:mysql://", "mysql://") + " as " + user;
    }

    public synchronized void close() {
        try {
            if (connection != null) {
                connection.close();
            }
        } catch (SQLException ignored) {
            // closing on exit
        }
    }
}
