package pe.tiendasmass.negocio;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;

/**
 * Días de calendario que faltan para la caducidad de un lote.
 *
 * <p>La operación normal toma la fecha de hoy en America/Lima. Las pruebas
 * pasan una fecha de referencia explícita para no depender del reloj.
 */
public final class CalculadoraVencimiento {

    /** Zona usada cuando no se entrega una fecha de referencia. */
    public static final ZoneId ZONA_LIMA = ZoneId.of("America/Lima");

    private CalculadoraVencimiento() {
    }

    /** Fecha civil de hoy en America/Lima. */
    public static LocalDate hoy() {
        return LocalDate.now(ZONA_LIMA);
    }

    /**
     * Días desde la fecha de referencia hasta la caducidad.
     * Un resultado negativo indica que el lote ya venció. Cero indica que vence ese día.
     */
    public static long diasRestantes(LocalDate fechaCaducidad, LocalDate fechaReferencia) {
        LocalDate caducidad = exigirFecha(fechaCaducidad, "fecha de caducidad");
        LocalDate referencia = exigirFecha(fechaReferencia, "fecha de referencia");
        return ChronoUnit.DAYS.between(referencia, caducidad);
    }

    /** Verdadero solo cuando la caducidad es anterior a la fecha de referencia. */
    public static boolean estaVencido(LocalDate fechaCaducidad, LocalDate fechaReferencia) {
        return diasRestantes(fechaCaducidad, fechaReferencia) < 0;
    }

    /**
     * Interpreta una fecha ISO {@code AAAA-MM-DD}, el formato guardado en el catálogo.
     * Rechaza nulos, vacíos y textos que no sean una fecha real.
     */
    public static LocalDate parsearFecha(String fecha) {
        if (fecha == null || fecha.isBlank()) {
            throw new IllegalArgumentException("La fecha es obligatoria.");
        }
        String texto = fecha.trim();
        try {
            return LocalDate.parse(texto);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("La fecha es inválida: " + texto + ".", e);
        }
    }

    private static LocalDate exigirFecha(LocalDate fecha, String nombre) {
        if (fecha == null) {
            throw new IllegalArgumentException("La " + nombre + " es obligatoria.");
        }
        return fecha;
    }
}
