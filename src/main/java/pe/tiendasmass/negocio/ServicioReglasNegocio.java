package pe.tiendasmass.negocio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Aplica la caducidad, el color, el descuento y la disponibilidad de un lote.
 *
 * <p>Las reglas de días y porcentajes salen de {@link PoliticaDescuento#provisional()}
 * y siguen pendientes de aprobación grupal. El servicio no lee la base ni
 * guarda el resultado: cada evaluación se calcula al momento.
 */
public final class ServicioReglasNegocio {

    private final PoliticaDescuento politica;

    /** Usa la política provisional, igual para perecibles y no perecibles. */
    public ServicioReglasNegocio() {
        this(PoliticaDescuento.provisional());
    }

    public ServicioReglasNegocio(PoliticaDescuento politica) {
        if (politica == null) {
            throw new IllegalArgumentException("La política de descuento es obligatoria.");
        }
        this.politica = politica;
    }

    /** Evalúa con la fecha de hoy en America/Lima. */
    public EvaluacionLote evaluar(DatosLote lote) {
        return evaluar(lote, CalculadoraVencimiento.hoy());
    }

    /** Evalúa un lote contra una fecha de referencia elegida por quien prueba. */
    public EvaluacionLote evaluar(DatosLote lote, LocalDate fechaReferencia) {
        if (lote == null) {
            throw new IllegalArgumentException("El lote es obligatorio.");
        }
        return evaluar(
                lote.fechaCaducidad(),
                fechaReferencia,
                lote.precioRegular(),
                lote.cantidadUnidades(),
                lote.categoria());
    }

    /** Evalúa cada lote con la fecha de hoy en America/Lima, en el mismo orden. */
    public List<EvaluacionLote> evaluarTodos(List<DatosLote> lotes) {
        return evaluarTodos(lotes, CalculadoraVencimiento.hoy());
    }

    /** Evalúa cada lote contra la misma fecha de referencia, en el mismo orden. */
    public List<EvaluacionLote> evaluarTodos(List<DatosLote> lotes, LocalDate fechaReferencia) {
        if (lotes == null) {
            throw new IllegalArgumentException("La lista de lotes es obligatoria.");
        }
        List<EvaluacionLote> resultado = new ArrayList<>();
        for (DatosLote lote : lotes) {
            resultado.add(evaluar(lote, fechaReferencia));
        }
        return List.copyOf(resultado);
    }

    /**
     * Atajo para fechas de texto del catálogo ({@code AAAA-MM-DD}) y el precio
     * {@code double}. La fecha de referencia es hoy en America/Lima.
     */
    public EvaluacionLote evaluar(
            String fechaCaducidad,
            double precioRegular,
            int cantidadUnidades,
            String categoria) {
        return evaluar(
                CalculadoraVencimiento.parsearFecha(fechaCaducidad),
                CalculadoraVencimiento.hoy(),
                precioDesde(precioRegular),
                cantidadUnidades,
                categoria);
    }

    /**
     * Atajo de prueba: fecha de caducidad y fecha de referencia en texto ISO,
     * precio {@code double} convertido con {@link BigDecimal#valueOf(double)}.
     */
    public EvaluacionLote evaluar(
            String fechaCaducidad,
            String fechaReferencia,
            double precioRegular,
            int cantidadUnidades,
            String categoria) {
        return evaluar(
                CalculadoraVencimiento.parsearFecha(fechaCaducidad),
                CalculadoraVencimiento.parsearFecha(fechaReferencia),
                precioDesde(precioRegular),
                cantidadUnidades,
                categoria);
    }

    public EvaluacionLote evaluar(
            LocalDate fechaCaducidad,
            LocalDate fechaReferencia,
            double precioRegular,
            int cantidadUnidades,
            String categoria) {
        return evaluar(
                fechaCaducidad,
                fechaReferencia,
                precioDesde(precioRegular),
                cantidadUnidades,
                categoria);
    }

    /**
     * Regla completa. Rechaza precios y cantidades negativos y fechas nulas.
     * Una cantidad cero no es un error: deja la venta no disponible.
     */
    public EvaluacionLote evaluar(
            LocalDate fechaCaducidad,
            LocalDate fechaReferencia,
            BigDecimal precioRegular,
            int cantidadUnidades,
            String categoria) {
        if (cantidadUnidades < 0) {
            throw new IllegalArgumentException("La cantidad de unidades no puede ser negativa.");
        }
        BigDecimal precio = validarPrecio(precioRegular);
        long dias = CalculadoraVencimiento.diasRestantes(fechaCaducidad, fechaReferencia);
        NivelAlerta nivel = politica.clasificar(dias, categoria);
        BigDecimal porcentaje = politica.porcentaje(dias, categoria);

        if (nivel.bloqueaVenta()) {
            EstadoLote estado = nivel == NivelAlerta.VENCE_HOY ? EstadoLote.VENCE_HOY : EstadoLote.VENCIDO;
            return new EvaluacionLote(dias, estado, nivel, nivel.color(), null, precio, null, false);
        }
        if (cantidadUnidades == 0) {
            return new EvaluacionLote(
                    dias, EstadoLote.SIN_STOCK, nivel, nivel.color(), porcentaje, precio, null, false);
        }
        BigDecimal precioFinal = politica.precioUnitarioFinal(precio, porcentaje);
        return new EvaluacionLote(
                dias, EstadoLote.DISPONIBLE, nivel, nivel.color(), porcentaje, precio, precioFinal, true);
    }

    private static BigDecimal validarPrecio(BigDecimal precioRegular) {
        if (precioRegular == null) {
            throw new IllegalArgumentException("El precio regular es obligatorio.");
        }
        if (precioRegular.signum() < 0) {
            throw new IllegalArgumentException("El precio regular no puede ser negativo.");
        }
        return precioRegular.setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal precioDesde(double precioRegular) {
        if (Double.isNaN(precioRegular) || Double.isInfinite(precioRegular)) {
            throw new IllegalArgumentException("El precio regular es inválido.");
        }
        return BigDecimal.valueOf(precioRegular);
    }
}
