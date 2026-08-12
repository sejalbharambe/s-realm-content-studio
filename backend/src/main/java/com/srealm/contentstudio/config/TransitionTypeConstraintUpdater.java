package com.srealm.contentstudio.config;

import com.srealm.contentstudio.domain.TransitionType;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Keeps Hibernate-created PostgreSQL enum checks compatible when enum values are expanded. */
@Component
public class TransitionTypeConstraintUpdater implements ApplicationRunner {

  private static final Logger LOGGER =
      LoggerFactory.getLogger(TransitionTypeConstraintUpdater.class);
  private static final String TABLE_NAME = "video_projects";
  private static final String COLUMN_NAME = "transition_type";

  private final DataSource dataSource;

  public TransitionTypeConstraintUpdater(DataSource dataSource) {
    this.dataSource = dataSource;
  }

  @Override
  public void run(ApplicationArguments args) throws Exception {
    try (Connection connection = dataSource.getConnection()) {
      if (!isPostgres(connection)) {
        return;
      }
      updateStaleConstraints(connection);
    }
  }

  private boolean isPostgres(Connection connection) throws SQLException {
    return connection
        .getMetaData()
        .getDatabaseProductName()
        .toLowerCase(Locale.ROOT)
        .contains("postgresql");
  }

  private void updateStaleConstraints(Connection connection) throws SQLException {
    boolean originalAutoCommit = connection.getAutoCommit();
    connection.setAutoCommit(false);
    try {
      String schema = connection.getSchema();
      List<CheckConstraint> constraints = findTransitionConstraints(connection, schema);
      for (CheckConstraint constraint : constraints) {
        if (!supportsEveryTransition(constraint.definition())) {
          replaceConstraint(connection, schema, constraint.name());
          LOGGER.info(
              "Updated PostgreSQL constraint {} for the expanded transition catalog",
              constraint.name());
        }
      }
      connection.commit();
    } catch (SQLException exception) {
      connection.rollback();
      throw exception;
    } finally {
      connection.setAutoCommit(originalAutoCommit);
    }
  }

  private List<CheckConstraint> findTransitionConstraints(Connection connection, String schema)
      throws SQLException {
    String sql =
        """
        SELECT constraint_info.conname, pg_get_constraintdef(constraint_info.oid)
        FROM pg_constraint constraint_info
        JOIN pg_class table_info ON table_info.oid = constraint_info.conrelid
        JOIN pg_namespace schema_info ON schema_info.oid = table_info.relnamespace
        WHERE schema_info.nspname = ?
          AND table_info.relname = ?
          AND constraint_info.contype = 'c'
          AND pg_get_constraintdef(constraint_info.oid) LIKE ?
        """;
    List<CheckConstraint> constraints = new ArrayList<>();
    try (PreparedStatement statement = connection.prepareStatement(sql)) {
      statement.setString(1, schema);
      statement.setString(2, TABLE_NAME);
      statement.setString(3, "%" + COLUMN_NAME + "%");
      try (ResultSet results = statement.executeQuery()) {
        while (results.next()) {
          constraints.add(new CheckConstraint(results.getString(1), results.getString(2)));
        }
      }
    }
    return constraints;
  }

  private void replaceConstraint(Connection connection, String schema, String constraintName)
      throws SQLException {
    String qualifiedTable = quoteIdentifier(schema) + "." + quoteIdentifier(TABLE_NAME);
    String quotedConstraint = quoteIdentifier(constraintName);
    try (Statement statement = connection.createStatement()) {
      statement.execute(
          "ALTER TABLE " + qualifiedTable + " DROP CONSTRAINT " + quotedConstraint);
      statement.execute(
          "ALTER TABLE "
              + qualifiedTable
              + " ADD CONSTRAINT "
              + quotedConstraint
              + " CHECK ("
              + quoteIdentifier(COLUMN_NAME)
              + " IN ("
              + transitionValuesSql()
              + "))");
    }
  }

  static boolean supportsEveryTransition(String definition) {
    return definition != null
        && Arrays.stream(TransitionType.values())
            .allMatch(value -> definition.contains("'" + value.name() + "'"));
  }

  static String transitionValuesSql() {
    return Arrays.stream(TransitionType.values())
        .map(value -> "'" + value.name() + "'")
        .collect(Collectors.joining(", "));
  }

  private static String quoteIdentifier(String identifier) {
    return "\"" + identifier.replace("\"", "\"\"") + "\"";
  }

  private record CheckConstraint(String name, String definition) {}
}
