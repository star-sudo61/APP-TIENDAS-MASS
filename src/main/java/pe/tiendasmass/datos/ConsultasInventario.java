package pe.tiendasmass.datos;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.sqlite.SQLiteErrorCode;
import org.sqlite.SQLiteException;

/**
 * Consultas del catálogo: lotes unidos al producto, filtro por categoría
 * y alta de lotes nuevos.
 */
public final class ConsultasInventario implements AutoCloseable {
    private static final String SELECT_LOTES = """
            SELECT l.lote_id, l.sku, p.nombre, p.categoria, p.precio_regular,
                   l.cantidad_unidades, l.fecha_ingreso, l.fecha_caducidad
            FROM lotes l
            INNER JOIN productos p ON p.sku = l.sku
            """;

    private final Connection conexion;

    public ConsultasInventario() throws SQLException {
        this(ConexionDatos.BASE_POR_DEFECTO);
    }

    public ConsultasInventario(Path baseDatos) throws SQLException {
        this.conexion = ConexionDatos.abrir(baseDatos);
    }

    /** Lista todos los lotes con el nombre, la categoría y el precio del producto. */
    public List<LoteConProducto> listarLotes() throws SQLException {
        String sql = SELECT_LOTES + " ORDER BY l.lote_id";
        try (PreparedStatement ps = conexion.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return leerLotes(rs);
        }
    }

    /** Filtra los lotes cuya categoría de producto coincide, sin distinguir mayúsculas. */
    public List<LoteConProducto> filtrarPorCategoria(String categoria) throws SQLException {
        if (categoria == null || categoria.isBlank()) {
            throw new IllegalArgumentException("La categoría es obligatoria.");
        }
        String sql = SELECT_LOTES + " WHERE p.categoria = ? COLLATE NOCASE ORDER BY l.lote_id";
        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setString(1, categoria.trim());
            try (ResultSet rs = ps.executeQuery()) {
                return leerLotes(rs);
            }
        }
    }

    /**
     * Registra un lote nuevo. Rechaza identificadores repetidos y SKU que no existan
     * en productos.
     */
    public void registrarLote(
            String loteId,
            String sku,
            int cantidadUnidades,
            LocalDate fechaIngreso,
            LocalDate fechaCaducidad) throws SQLException {
        String lote = requerido(loteId, "lote_id");
        String producto = requerido(sku, "sku");
        if (cantidadUnidades < 0) {
            throw new IllegalArgumentException("cantidad_unidades no puede ser negativa.");
        }
        if (fechaIngreso == null || fechaCaducidad == null) {
            throw new IllegalArgumentException("fecha_ingreso y fecha_caducidad son obligatorias.");
        }
        if (!existeProducto(producto)) {
            throw new IllegalArgumentException("No existe el producto con sku " + producto + ".");
        }

        String sql = """
                INSERT INTO lotes (lote_id, sku, cantidad_unidades, fecha_ingreso, fecha_caducidad)
                VALUES (?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setString(1, lote);
            ps.setString(2, producto);
            ps.setInt(3, cantidadUnidades);
            ps.setString(4, fechaIngreso.toString());
            ps.setString(5, fechaCaducidad.toString());
            ps.executeUpdate();
        } catch (SQLiteException e) {
            if (e.getResultCode() == SQLiteErrorCode.SQLITE_CONSTRAINT_PRIMARYKEY
                    || e.getResultCode() == SQLiteErrorCode.SQLITE_CONSTRAINT_UNIQUE) {
                throw new IllegalArgumentException("Ya existe un lote con lote_id " + lote + ".", e);
            }
            throw e;
        }
    }

    @Override
    public void close() throws SQLException {
        conexion.close();
    }

    private boolean existeProducto(String sku) throws SQLException {
        try (PreparedStatement ps = conexion.prepareStatement("SELECT 1 FROM productos WHERE sku = ?")) {
            ps.setString(1, sku);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private static List<LoteConProducto> leerLotes(ResultSet rs) throws SQLException {
        List<LoteConProducto> lotes = new ArrayList<>();
        while (rs.next()) {
            lotes.add(new LoteConProducto(
                    rs.getString("lote_id"),
                    rs.getString("sku"),
                    rs.getString("nombre"),
                    rs.getString("categoria"),
                    rs.getDouble("precio_regular"),
                    rs.getInt("cantidad_unidades"),
                    LocalDate.parse(rs.getString("fecha_ingreso")),
                    LocalDate.parse(rs.getString("fecha_caducidad"))));
        }
        return lotes;
    }

    private static String requerido(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(campo + " es obligatorio.");
        }
        return valor.trim();
    }
}
