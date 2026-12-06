package pe.tiendasmass.interfaz;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Descuento progresivo según los días que faltan para la fecha de caducidad.
 * La fecha de referencia es el día en que se consulta el inventario.
 *
 * <ul>
 *   <li>Más de 14 días: sin descuento</li>
 *   <li>De 8 a 14 días: 15 %</li>
 *   <li>De 4 a 7 días: 30 %</li>
 *   <li>De 1 a 3 días: 50 %</li>
 *   <li>Vence hoy: 70 %</li>
 *   <li>Fecha anterior a hoy: vencido, no se vende</li>
 * </ul>
 */
public final class DescuentoProgresivo {
    public static final String LEYENDA = """
            Más de 14 días: sin descuento. De 8 a 14 días: 15 %. De 4 a 7 días: 30 %. \
            De 1 a 3 días: 50 %. Vence hoy: 70 %. Fecha anterior a hoy: vencido, no se vende.""";

    private DescuentoProgresivo() {
    }

    public record Resultado(int diasRestantes, int porcentaje, String estado, Double precioOferta) {
        public boolean vencido() {
            return diasRestantes < 0;
        }
    }

    public static Resultado aplicar(LocalDate hoy, LocalDate fechaCaducidad, double precioRegular) {
        if (hoy == null || fechaCaducidad == null) {
            throw new IllegalArgumentException("La fecha de hoy y la de caducidad son obligatorias.");
        }
        int dias = (int) ChronoUnit.DAYS.between(hoy, fechaCaducidad);
        if (dias < 0) {
            return new Resultado(dias, 0, "Vencido", null);
        }

        int porcentaje;
        String estado;
        if (dias == 0) {
            porcentaje = 70;
            estado = "Último día";
        } else if (dias <= 3) {
            porcentaje = 50;
            estado = "Urgente";
        } else if (dias <= 7) {
            porcentaje = 30;
            estado = "Alerta";
        } else if (dias <= 14) {
            porcentaje = 15;
            estado = "Próximo";
        } else {
            porcentaje = 0;
            estado = "Sin descuento";
        }

        BigDecimal precio = BigDecimal.valueOf(precioRegular)
                .multiply(BigDecimal.valueOf(100 - porcentaje))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        return new Resultado(dias, porcentaje, estado, precio.doubleValue());
    }
}
