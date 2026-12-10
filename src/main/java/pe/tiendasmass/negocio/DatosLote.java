package pe.tiendasmass.negocio;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Datos mínimos para evaluar un lote sin abrir SQLite ni depender de
 * {@code LoteConProducto}. Al integrar el catálogo se copian desde cada lote
 * la caducidad, el precio regular, las unidades y la categoría.
 */
public record DatosLote(
        LocalDate fechaCaducidad,
        BigDecimal precioRegular,
        int cantidadUnidades,
        String categoria) {

    /**
     * Convierte el precio {@code double} del catálogo con {@link BigDecimal#valueOf(double)}.
     */
    public DatosLote(LocalDate fechaCaducidad, double precioRegular, int cantidadUnidades, String categoria) {
        this(fechaCaducidad, precioEnDecimal(precioRegular), cantidadUnidades, categoria);
    }

    private static BigDecimal precioEnDecimal(double precioRegular) {
        if (Double.isNaN(precioRegular) || Double.isInfinite(precioRegular)) {
            throw new IllegalArgumentException("El precio regular es inválido.");
        }
        return BigDecimal.valueOf(precioRegular);
    }
}
