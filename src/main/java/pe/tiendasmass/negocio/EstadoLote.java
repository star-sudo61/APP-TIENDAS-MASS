package pe.tiendasmass.negocio;

/**
 * Situación comercial del lote, distinta del color de alerta.
 *
 * <p>Si la caducidad es hoy o ya pasó, ese bloqueo define el estado aunque el
 * stock también sea cero. El stock agotado se informa solo cuando el lote
 * todavía está dentro de un tramo vigente. En todos esos casos la venta queda
 * cerrada.
 */
public enum EstadoLote {
    DISPONIBLE("Disponible para la venta"),
    VENCE_HOY("Vence hoy: venta bloqueada de forma preventiva"),
    VENCIDO("Producto vencido: venta bloqueada"),
    SIN_STOCK("Stock agotado: venta no disponible");

    private final String descripcion;

    EstadoLote(String descripcion) {
        this.descripcion = descripcion;
    }

    public String descripcion() {
        return descripcion;
    }
}
