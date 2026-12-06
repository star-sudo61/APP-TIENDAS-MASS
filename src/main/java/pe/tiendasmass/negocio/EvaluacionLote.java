package pe.tiendasmass.negocio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Resultado calculado de un lote. No se persiste: los días, el color y el
 * precio final dependen de la fecha de referencia y de la política vigente.
 *
 * <p>{@code precioFinal} es {@code null} cuando la venta está bloqueada o no
 * disponible. Ese nulo significa que no hay un precio de venta utilizable.
 */
public record EvaluacionLote(
        long diasRestantes,
        EstadoLote estado,
        NivelAlerta nivel,
        String color,
        BigDecimal porcentajeDescuento,
        BigDecimal precioRegular,
        BigDecimal precioFinal,
        boolean ventaDisponible) {

    public EvaluacionLote {
        Objects.requireNonNull(estado, "El estado es obligatorio.");
        Objects.requireNonNull(nivel, "El nivel de alerta es obligatorio.");
        Objects.requireNonNull(precioRegular, "El precio regular es obligatorio.");
        if (!Objects.equals(color, nivel.color())) {
            throw new IllegalArgumentException("El color no corresponde al nivel de alerta.");
        }
        if (precioRegular.signum() < 0) {
            throw new IllegalArgumentException("El precio regular no puede ser negativo.");
        }
        if (ventaDisponible && precioFinal == null) {
            throw new IllegalArgumentException("Una venta disponible requiere precio final.");
        }
        if (!ventaDisponible && precioFinal != null) {
            throw new IllegalArgumentException(
                    "Un lote bloqueado o sin stock no debe exponer un precio de venta.");
        }
        if (nivel.bloqueaVenta() && porcentajeDescuento != null) {
            throw new IllegalArgumentException(
                    "Un lote bloqueado por la fecha no tiene porcentaje de descuento.");
        }
        if (!nivel.bloqueaVenta() && porcentajeDescuento == null) {
            throw new IllegalArgumentException("El porcentaje de descuento es obligatorio en un tramo vigente.");
        }

        precioRegular = precioRegular.setScale(2, RoundingMode.HALF_UP);
        if (precioFinal != null) {
            precioFinal = precioFinal.setScale(2, RoundingMode.HALF_UP);
        }
        if (porcentajeDescuento != null) {
            porcentajeDescuento = porcentajeDescuento.setScale(2, RoundingMode.HALF_UP);
        }
    }
}
