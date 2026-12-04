package pe.tiendasmass.datos;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Carga inicial de productos y lotes. Volver a ejecutarlo no duplica filas:
 * cada sku y cada lote_id se insertan solo si todavía no están en la base.
 */
public final class CargarDatos {
    private static final int PRODUCTOS_ESPERADOS = 70;
    private static final int LOTES_ESPERADOS = 216;

    private CargarDatos() {
    }

    public static void main(String[] args) throws Exception {
        Path productosCsv = Path.of("data", "productos_peru.csv");
        Path lotesCsv = Path.of("data", "lotes_inventario.csv");
        Path baseDatos = ConexionDatos.BASE_POR_DEFECTO;
        if (args.length >= 3) {
            productosCsv = Path.of(args[0]);
            lotesCsv = Path.of(args[1]);
            baseDatos = Path.of(args[2]);
        }

        ResultadoCarga resultado = cargar(productosCsv, lotesCsv, baseDatos);
        System.out.printf(
                "Productos insertados: %d (omitidos por ya existir: %d). Presentes del archivo: %d%n",
                resultado.productosInsertados, resultado.productosOmitidos, resultado.productosEnBase);
        System.out.printf(
                "Lotes insertados: %d (omitidos por ya existir: %d). Presentes del archivo: %d%n",
                resultado.lotesInsertados, resultado.lotesOmitidos, resultado.lotesEnBase);
        System.out.println("Base de datos: " + baseDatos.toAbsolutePath());
    }

    public static ResultadoCarga cargar(Path productosCsv, Path lotesCsv, Path baseDatos)
            throws IOException, SQLException {
        List<String[]> productos = leerCsv(productosCsv, "sku", 4);
        List<String[]> lotes = leerCsv(lotesCsv, "lote_id", 5);
        if (productos.size() != PRODUCTOS_ESPERADOS || lotes.size() != LOTES_ESPERADOS) {
            throw new IllegalArgumentException("Se esperaban " + PRODUCTOS_ESPERADOS
                    + " productos y " + LOTES_ESPERADOS + " lotes; los CSV traen "
                    + productos.size() + " y " + lotes.size() + ".");
        }
        exigirClavesUnicas(productos, 0, "sku", productosCsv);
        exigirClavesUnicas(lotes, 0, "lote_id", lotesCsv);

        try (Connection conexion = ConexionDatos.abrir(baseDatos)) {
            conexion.setAutoCommit(false);
            int productosInsertados = insertarProductos(conexion, productos);
            int lotesInsertados = insertarLotes(conexion, lotes);
            conexion.commit();

            int productosEnBase = contarClaves(conexion, "productos", "sku", productos);
            int lotesEnBase = contarClaves(conexion, "lotes", "lote_id", lotes);
            if (productosEnBase != PRODUCTOS_ESPERADOS || lotesEnBase != LOTES_ESPERADOS) {
                throw new SQLException("Tras la carga hay " + productosEnBase
                        + " productos y " + lotesEnBase + " lotes del archivo; se esperaban "
                        + PRODUCTOS_ESPERADOS + " y " + LOTES_ESPERADOS + ".");
            }
            return new ResultadoCarga(
                    productosInsertados,
                    productos.size() - productosInsertados,
                    productosEnBase,
                    lotesInsertados,
                    lotes.size() - lotesInsertados,
                    lotesEnBase);
        }
    }

    private static int insertarProductos(Connection conexion, List<String[]> filas) throws SQLException {
        String sql = """
                INSERT OR IGNORE INTO productos (sku, nombre, categoria, precio_regular)
                VALUES (?, ?, ?, ?)
                """;
        int insertados = 0;
        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            for (String[] fila : filas) {
                ps.setString(1, fila[0]);
                ps.setString(2, fila[1]);
                ps.setString(3, fila[2]);
                ps.setDouble(4, Double.parseDouble(fila[3]));
                insertados += ps.executeUpdate();
            }
        }
        return insertados;
    }

    private static int insertarLotes(Connection conexion, List<String[]> filas) throws SQLException {
        String sql = """
                INSERT OR IGNORE INTO lotes
                    (lote_id, sku, cantidad_unidades, fecha_ingreso, fecha_caducidad)
                VALUES (?, ?, ?, ?, ?)
                """;
        int insertados = 0;
        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            for (String[] fila : filas) {
                ps.setString(1, fila[0]);
                ps.setString(2, fila[1]);
                ps.setInt(3, Integer.parseInt(fila[2]));
                ps.setString(4, fila[3]);
                ps.setString(5, fila[4]);
                insertados += ps.executeUpdate();
            }
        }
        return insertados;
    }

    private static int contarClaves(Connection conexion, String tabla, String columna, List<String[]> filas)
            throws SQLException {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM ")
                .append(tabla)
                .append(" WHERE ")
                .append(columna)
                .append(" IN (");
        sql.append("?,".repeat(filas.size()));
        sql.setLength(sql.length() - 1);
        sql.append(")");
        try (PreparedStatement ps = conexion.prepareStatement(sql.toString())) {
            for (int i = 0; i < filas.size(); i++) {
                ps.setString(i + 1, filas.get(i)[0]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private static void exigirClavesUnicas(List<String[]> filas, int columna, String nombre, Path archivo) {
        Set<String> vistas = new HashSet<>();
        for (String[] fila : filas) {
            if (!vistas.add(fila[columna])) {
                throw new IllegalArgumentException(
                        "Clave duplicada en " + archivo + ": " + nombre + "=" + fila[columna]);
            }
        }
    }

    private static List<String[]> leerCsv(Path archivo, String encabezado, int columnas) throws IOException {
        List<String> lineas = Files.readAllLines(archivo, StandardCharsets.UTF_8);
        if (lineas.isEmpty()) {
            throw new IllegalArgumentException("El archivo está vacío: " + archivo);
        }
        int inicio = 0;
        List<String> cabecera = columnas(lineas.get(0).replace("\uFEFF", ""));
        if (!cabecera.isEmpty() && cabecera.get(0).equalsIgnoreCase(encabezado)) {
            inicio = 1;
        }
        List<String[]> filas = new ArrayList<>();
        for (int i = inicio; i < lineas.size(); i++) {
            String linea = lineas.get(i).trim();
            if (linea.isEmpty()) {
                continue;
            }
            List<String> campos = columnas(linea);
            if (campos.size() != columnas) {
                throw new IllegalArgumentException(
                        archivo + " línea " + (i + 1) + ": se esperaban " + columnas + " columnas.");
            }
            String[] fila = new String[columnas];
            for (int c = 0; c < columnas; c++) {
                fila[c] = campos.get(c).trim();
                if (fila[c].isEmpty()) {
                    throw new IllegalArgumentException(archivo + " línea " + (i + 1) + ": hay un campo vacío.");
                }
            }
            filas.add(fila);
        }
        return filas;
    }

    static List<String> columnas(String linea) {
        List<String> columnas = new ArrayList<>();
        StringBuilder actual = new StringBuilder();
        boolean entreComillas = false;
        for (int i = 0; i < linea.length(); i++) {
            char c = linea.charAt(i);
            if (c == '"') {
                if (entreComillas && i + 1 < linea.length() && linea.charAt(i + 1) == '"') {
                    actual.append('"');
                    i++;
                } else {
                    entreComillas = !entreComillas;
                }
            } else if (c == ',' && !entreComillas) {
                columnas.add(actual.toString());
                actual.setLength(0);
            } else {
                actual.append(c);
            }
        }
        columnas.add(actual.toString());
        return columnas;
    }

    public record ResultadoCarga(
            int productosInsertados,
            int productosOmitidos,
            int productosEnBase,
            int lotesInsertados,
            int lotesOmitidos,
            int lotesEnBase) {
    }
}
