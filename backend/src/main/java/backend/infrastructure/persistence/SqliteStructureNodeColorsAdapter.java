package backend.infrastructure.persistence;

import backend.application.port.out.StructureNodeColorsPort;
import backend.domain.model.ProjectKeyModel;
import backend.domain.model.StructureNodeColorModel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

/**
 * Stores the structure node colors in the SQLite database etc/dependencyGraphAnalyzer.sqlite,
 * looked up from the repository root or from backend/. The schema is created when missing.
 */
@Component
public class SqliteStructureNodeColorsAdapter implements StructureNodeColorsPort {
    static final Path DATABASE_RELATIVE_PATH = Path.of("etc", "dependencyGraphAnalyzer.sqlite");

    private static final String CREATE_TABLE = """
            CREATE TABLE IF NOT EXISTS structure_node_color (
                generator  TEXT NOT NULL,
                project_id TEXT NOT NULL,
                node_name  TEXT NOT NULL,
                color      TEXT NOT NULL,
                updated_at TEXT NOT NULL,
                PRIMARY KEY (generator, project_id, node_name)
            )
            """;
    private static final String SELECT_BY_PROJECT = """
            SELECT node_name, color FROM structure_node_color
            WHERE generator = ? AND project_id = ?
            ORDER BY node_name
            """;
    private static final String UPSERT = """
            INSERT INTO structure_node_color (generator, project_id, node_name, color, updated_at)
            VALUES (?, ?, ?, ?, ?)
            ON CONFLICT (generator, project_id, node_name)
            DO UPDATE SET color = excluded.color, updated_at = excluded.updated_at
            """;

    private final String jdbcUrl;
    private boolean schemaReady;

    public SqliteStructureNodeColorsAdapter() {
        this.jdbcUrl = "jdbc:sqlite:" + resolveDatabasePath();
    }

    @Override
    public synchronized List<StructureNodeColorModel> findByProject(ProjectKeyModel project) {
        try (Connection connection = openConnection();
             PreparedStatement statement = connection.prepareStatement(SELECT_BY_PROJECT)) {
            statement.setString(1, project.generator().name());
            statement.setString(2, project.projectId());
            List<StructureNodeColorModel> colors = new ArrayList<>();
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    colors.add(new StructureNodeColorModel(resultSet.getString(1), resultSet.getString(2)));
                }
            }
            return colors;
        } catch (SQLException e) {
            throw new IllegalStateException("Failed reading structure node colors of project "
                    + project.generator() + ":" + project.projectId() + " from " + jdbcUrl, e);
        }
    }

    @Override
    public synchronized void saveAll(ProjectKeyModel project, List<StructureNodeColorModel> colors) {
        String updatedAt = Instant.now().toString();
        try (Connection connection = openConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement(UPSERT)) {
                for (StructureNodeColorModel color : colors) {
                    statement.setString(1, project.generator().name());
                    statement.setString(2, project.projectId());
                    statement.setString(3, color.nodeName());
                    statement.setString(4, color.color());
                    statement.setString(5, updatedAt);
                    statement.addBatch();
                }
                statement.executeBatch();
                connection.commit();
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed writing structure node colors of project "
                    + project.generator() + ":" + project.projectId() + " to " + jdbcUrl, e);
        }
    }

    private Connection openConnection() throws SQLException {
        Connection connection = DriverManager.getConnection(jdbcUrl);
        if (!schemaReady) {
            try (Statement statement = connection.createStatement()) {
                statement.execute(CREATE_TABLE);
            } catch (SQLException e) {
                connection.close();
                throw e;
            }
            schemaReady = true;
        }
        return connection;
    }

    /** Prefers an existing database; otherwise creates it in the first existing etc/ folder. */
    private static Path resolveDatabasePath() {
        List<Path> candidates = List.of(DATABASE_RELATIVE_PATH, Path.of("..").resolve(DATABASE_RELATIVE_PATH));
        return candidates.stream()
                .filter(Files::isRegularFile)
                .findFirst()
                .or(() -> candidates.stream().filter(path -> Files.isDirectory(path.getParent())).findFirst())
                .map(path -> path.toAbsolutePath().normalize())
                .orElseThrow(() -> new IllegalStateException(
                        "etc/ folder not found for SQLite database " + DATABASE_RELATIVE_PATH));
    }
}
