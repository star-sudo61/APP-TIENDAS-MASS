package pe.tiendasmass.datos;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/** Abre la base SQLite del catálogo y crea las tablas si aún no existen. */
public final class ConexionDatos {
    public static final Path BASE_POR_DEFECTO = Path.of("data", "tiendas_mass.db");

    private ConexionDatos() {
    }

    public static Connection abrir(Path archivo) throws SQLException {
        Path absoluto = archivo.toAbsolutePath();
        Path directorio = absoluto.getParent();
        if (directorio != null) {
            try {
                Files.createDirectories(directorio);
            } catch (IOException e) {
                throw new SQLException("No se pudo crear el directorio de la base de datos: " + directorio, e);
            }
        }
        Connection conexion = DriverManager.getConnection("jdbc:sqlite:" + absoluto);
        try (Statement pragma = conexion.createStatement()) {
            pragma.execute("PRAGMA foreign_keys = ON");
        }
        crearEsquema(conexion);
        return conexion;
    }

    public static void crearEsquema(Connection conexion) throws SQLException {
        try (Statement st = conexion.createStatement()) {
            st.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS productos (
                        sku TEXT PRIMARY KEY,
                        nombre TEXT NOT NULL,
                        categoria TEXT NOT NULL,
                        precio_regular REAL NOT NULL CHECK (precio_regular >= 0)
                    )
                    """);
            st.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS lotes (
                        lote_id TEXT PRIMARY KEY,
                        sku TEXT NOT NULL,
                        cantidad_unidades INTEGER NOT NULL CHECK (cantidad_unidades >= 0),
                        fecha_ingreso TEXT NOT NULL,
                        fecha_caducidad TEXT NOT NULL,
                        FOREIGN KEY (sku) REFERENCES productos (sku)
                    )
                    """);
            st.executeUpdate("CREATE INDEX IF NOT EXISTS idx_lotes_sku ON lotes (sku)");
            st.executeUpdate("CREATE INDEX IF NOT EXISTS idx_productos_categoria ON productos (categoria)");
        }
    }
}
