package pe.tiendasmass.datos;

import java.time.LocalDate;

/** Lote de inventario con los datos del producto al que pertenece. */
public record LoteConProducto(
        String loteId,
        String sku,
        String nombre,
        String categoria,
        double precioRegular,
        int cantidadUnidades,
        LocalDate fechaIngreso,
        LocalDate fechaCaducidad) {
}
