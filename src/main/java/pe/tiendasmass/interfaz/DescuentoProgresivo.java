package pe.tiendasmass.interfaz;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Descuento progresivo y estado de venta según los días para caducidad y stock disponible.
 * <ul>
 *   <li>Stock cero: venta no disponible</li>
 *   <li>Días negativos: producto vencido y venta bloqueada</li>
 *   <li>0 días: venta bloqueada preventivamente</li>
 *   <li>1 a 3 días: alerta roja y 30 % de descuento</li>
 *   <li>4 a 7 días: alerta amarilla y 10 % de descuento</li>
 *   <li>8 días o más: alerta verde y 0 % de descuento</li>
 * </ul>
 */
public final class DescuentoProgresivo {

    public static final String LEYENDA =
            "8+ días: Alerta verde (0%). 4 a 7 días: Alerta amarilla (10%). 1 a 3 días: Alerta roja (30%). "
            + "0 días: Venta bloqueada preventivamente. Días negativos: Producto vencido y venta bloqueada. Stock 0: Venta no disponible.";

    private DescuentoProgresivo() {
    }

    public record Resultado(int diasRestantes, int porcentaje, String estado, Double precioOferta, boolean bloqueado) {
        public boolean vencido() {
            return diasRestantes < 0;
        }
    }

    public static Resultado aplicar(LocalDate hoy, LocalDate fechaCaducidad, double precioRegular, int cantidadUnidades) {
        if (hoy == null || fechaCaducidad == null) {
            throw new IllegalArgumentException("La fecha de hoy y la de caducidad son obligatorias.");
        }

        int dias = (int) ChronoUnit.DAYS.between(hoy, fechaCaducidad);

        if (cantidadUnidades <= 0) {
            return new Resultado(dias, 0, "Venta no disponible (Sin stock)", null, true);
        }
        if (dias < 0) {
            return new Resultado(dias, 0, "Producto vencido (Bloqueado)", null, true);
        }
        if (dias == 0) {
            return new Resultado(dias, 0, "Bloqueado preventivamente", null, true);
        }

        int porcentaje;
        String estado;
        if (dias <= 3) {
            porcentaje = 30;
            estado = "Alerta roja";
        } else if (dias <= 7) {
            porcentaje = 10;
            estado = "Alerta amarilla";
        } else {
            porcentaje = 0;
            estado = "Alerta verde";
        }

        BigDecimal precio = BigDecimal.valueOf(precioRegular)
                .multiply(BigDecimal.valueOf(100 - porcentaje))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

        return new Resultado(dias, porcentaje, estado, precio.doubleValue(), false);
    }
}