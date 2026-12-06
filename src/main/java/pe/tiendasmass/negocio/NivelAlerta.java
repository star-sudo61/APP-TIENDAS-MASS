package pe.tiendasmass.negocio;

/**
 * Proximidad del lote a su fecha de caducidad.
 *
 * <p>Verde, amarillo y rojo son la escala propuesta, pendiente de aprobación
 * grupal. «Vence hoy» y «vencido» bloquean la venta y no usan esa escala.
 */
public enum NivelAlerta {
    VERDE("verde", false),
    AMARILLO("amarillo", false),
    ROJO("rojo", false),
    VENCE_HOY(null, true),
    VENCIDO(null, true);

    private final String color;
    private final boolean bloqueaVenta;

    NivelAlerta(String color, boolean bloqueaVenta) {
        this.color = color;
        this.bloqueaVenta = bloqueaVenta;
    }

    /**
     * Color de la escala propuesta, o {@code null} cuando la fecha bloquea la venta.
     */
    public String color() {
        return color;
    }

    /** Verdadero si no debe ofrecerse un precio de venta. */
    public boolean bloqueaVenta() {
        return bloqueaVenta;
    }
}
