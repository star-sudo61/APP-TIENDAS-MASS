package pe.tiendasmass.negocio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Umbrales de días y porcentajes de descuento.
 *
 * <p>{@link #provisional()} aplica la propuesta pendiente de aprobación grupal,
 * todavía no escrita en {@code prompts/interfaz-de-negocio.md}:
 * 8 días o más, 0 %; de 4 a 7 días, 10 %; de 1 a 3 días, 30 %.
 * Perecibles y no perecibles usan los mismos porcentajes hasta que se registre
 * un ajuste con {@link #conPorcentajesParaCategoria}.
 * Con 0 días o con días negativos no hay porcentaje: la venta se bloquea.
 */
public final class PoliticaDescuento {

    private static final BigDecimal CIEN = BigDecimal.valueOf(100);

    private final List<Tramo> tramosDefecto;
    private final Map<String, List<Tramo>> tramosPorCategoria;

    private PoliticaDescuento(List<Tramo> tramosDefecto, Map<String, List<Tramo>> tramosPorCategoria) {
        this.tramosDefecto = List.copyOf(tramosDefecto);
        this.tramosPorCategoria = Map.copyOf(tramosPorCategoria);
    }

    /** Propuesta inicial, sujeta a la aprobación del equipo. */
    public static PoliticaDescuento provisional() {
        return deUmbrales(
                1, 3, new BigDecimal("30.00"),
                4, 7, new BigDecimal("10.00"),
                8, new BigDecimal("0.00"));
    }

    /**
     * Arma tres tramos contiguos. El día 0 queda fuera: significa que el lote vence hoy.
     * El tramo verde no tiene tope superior.
     */
    public static PoliticaDescuento deUmbrales(
            int rojoDesde,
            int rojoHasta,
            BigDecimal porcentajeRojo,
            int amarilloDesde,
            int amarilloHasta,
            BigDecimal porcentajeAmarillo,
            int verdeDesde,
            BigDecimal porcentajeVerde) {
        if (rojoDesde < 1) {
            throw new IllegalArgumentException(
                    "El tramo rojo empieza en 1 día: 0 días significa que el lote vence hoy.");
        }
        if (rojoHasta < rojoDesde || amarilloHasta < amarilloDesde) {
            throw new IllegalArgumentException(
                    "Cada tramo debe tener el límite final mayor o igual que el inicial.");
        }
        if (amarilloDesde != rojoHasta + 1 || verdeDesde != amarilloHasta + 1) {
            throw new IllegalArgumentException(
                    "Los tramos deben ser contiguos: al rojo le sigue el amarillo y después el verde.");
        }
        List<Tramo> tramos = List.of(
                new Tramo(rojoDesde, rojoHasta, NivelAlerta.ROJO, normalizarPorcentaje(porcentajeRojo)),
                new Tramo(amarilloDesde, amarilloHasta, NivelAlerta.AMARILLO,
                        normalizarPorcentaje(porcentajeAmarillo)),
                new Tramo(verdeDesde, Long.MAX_VALUE, NivelAlerta.VERDE, normalizarPorcentaje(porcentajeVerde)));
        return new PoliticaDescuento(tramos, Map.of());
    }

    /**
     * Conserva los días de cada tramo y cambia solo los porcentajes de una categoría.
     * El resto de las categorías sigue con la política general.
     */
    public PoliticaDescuento conPorcentajesParaCategoria(
            String categoria,
            BigDecimal porcentajeVerde,
            BigDecimal porcentajeAmarillo,
            BigDecimal porcentajeRojo) {
        String clave = claveCategoria(categoria);
        if (clave.isEmpty()) {
            throw new IllegalArgumentException("La categoría es obligatoria para un ajuste específico.");
        }
        List<Tramo> ajustados = new ArrayList<>();
        for (Tramo tramo : tramosDefecto) {
            BigDecimal porcentaje = switch (tramo.nivel) {
                case VERDE -> porcentajeVerde;
                case AMARILLO -> porcentajeAmarillo;
                case ROJO -> porcentajeRojo;
                case VENCE_HOY, VENCIDO -> throw new IllegalStateException(
                        "Los tramos configurables no incluyen el bloqueo por fecha.");
            };
            ajustados.add(new Tramo(
                    tramo.diasMinimo, tramo.diasMaximo, tramo.nivel, normalizarPorcentaje(porcentaje)));
        }
        Map<String, List<Tramo>> copia = new HashMap<>(tramosPorCategoria);
        copia.put(clave, List.copyOf(ajustados));
        return new PoliticaDescuento(tramosDefecto, copia);
    }

    /** Nivel que corresponde a los días restantes, con el ajuste de categoría si existe. */
    public NivelAlerta clasificar(long diasRestantes, String categoria) {
        if (diasRestantes < 0) {
            return NivelAlerta.VENCIDO;
        }
        if (diasRestantes == 0) {
            return NivelAlerta.VENCE_HOY;
        }
        return tramoDe(diasRestantes, categoria).nivel;
    }

    /**
     * Porcentaje del tramo, entre 0 y 100. Devuelve {@code null} si el lote vence
     * hoy o ya venció, porque para esos casos no hay un descuento definido.
     */
    public BigDecimal porcentaje(long diasRestantes, String categoria) {
        if (diasRestantes <= 0) {
            return null;
        }
        return tramoDe(diasRestantes, categoria).porcentaje;
    }

    /**
     * Precio unitario con el descuento ya aplicado, redondeado a dos decimales
     * con {@link RoundingMode#HALF_UP}. No calcula un precio de venta bloqueada.
     */
    public BigDecimal precioUnitarioFinal(BigDecimal precioRegular, BigDecimal porcentaje) {
        if (precioRegular == null) {
            throw new IllegalArgumentException("El precio regular es obligatorio.");
        }
        if (precioRegular.signum() < 0) {
            throw new IllegalArgumentException("El precio regular no puede ser negativo.");
        }
        if (porcentaje == null) {
            throw new IllegalArgumentException(
                    "No hay precio de venta cuando el lote está bloqueado por la fecha.");
        }
        BigDecimal porcentajeValido = normalizarPorcentaje(porcentaje);
        BigDecimal base = precioRegular.setScale(2, RoundingMode.HALF_UP);
        BigDecimal factor = CIEN.subtract(porcentajeValido).divide(CIEN, 6, RoundingMode.HALF_UP);
        return base.multiply(factor).setScale(2, RoundingMode.HALF_UP);
    }

    private Tramo tramoDe(long diasRestantes, String categoria) {
        for (Tramo tramo : tramosDe(categoria)) {
            if (diasRestantes >= tramo.diasMinimo && diasRestantes <= tramo.diasMaximo) {
                return tramo;
            }
        }
        throw new IllegalStateException("No hay un tramo de descuento para " + diasRestantes + " días.");
    }

    private List<Tramo> tramosDe(String categoria) {
        String clave = claveCategoria(categoria);
        if (clave.isEmpty()) {
            return tramosDefecto;
        }
        return tramosPorCategoria.getOrDefault(clave, tramosDefecto);
    }

    private static String claveCategoria(String categoria) {
        if (categoria == null || categoria.isBlank()) {
            return "";
        }
        return categoria.trim().toLowerCase(Locale.ROOT);
    }

    private static BigDecimal normalizarPorcentaje(BigDecimal porcentaje) {
        if (porcentaje == null) {
            throw new IllegalArgumentException("El porcentaje de descuento es obligatorio.");
        }
        if (porcentaje.signum() < 0 || porcentaje.compareTo(CIEN) > 0) {
            throw new IllegalArgumentException("El porcentaje de descuento debe estar entre 0 y 100.");
        }
        return porcentaje.setScale(2, RoundingMode.HALF_UP);
    }

    /** Límites inclusivos de un tramo. El detalle queda dentro de la política. */
    private record Tramo(long diasMinimo, long diasMaximo, NivelAlerta nivel, BigDecimal porcentaje) {
    }
}
