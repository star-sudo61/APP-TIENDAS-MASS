package pe.tiendasmass.negocio;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Pruebas del módulo de reglas, sin JUnit ni otras librerías.
 * La fecha de referencia es el 5 de diciembre de 2026.
 * Los porcentajes 0 %, 10 % y 30 % siguen siendo una propuesta pendiente de aprobación grupal.
 */
public final class PruebasReglasNegocio {

    private static final LocalDate REFERENCIA = LocalDate.of(2026, 12, 5);
    private static final BigDecimal PRECIO = new BigDecimal("4.20");
    private static final String CATEGORIA = "Perecible";

    private static int aprobadas;
    private static int fallidas;

    private PruebasReglasNegocio() {
    }

    public static void main(String[] args) {
        ServicioReglasNegocio servicio = new ServicioReglasNegocio();
        System.out.println("Fecha de referencia: " + REFERENCIA);
        System.out.println();

        verificarDias(servicio, "15 días", REFERENCIA.plusDays(15), 15,
                EstadoLote.DISPONIBLE, NivelAlerta.VERDE, "verde", "0.00", "4.20", "4.20", true, 10);
        verificarDias(servicio, "8 días", REFERENCIA.plusDays(8), 8,
                EstadoLote.DISPONIBLE, NivelAlerta.VERDE, "verde", "0.00", "4.20", "4.20", true, 10);
        verificarDias(servicio, "7 días", REFERENCIA.plusDays(7), 7,
                EstadoLote.DISPONIBLE, NivelAlerta.AMARILLO, "amarillo", "10.00", "4.20", "3.78", true, 10);
        verificarDias(servicio, "4 días", REFERENCIA.plusDays(4), 4,
                EstadoLote.DISPONIBLE, NivelAlerta.AMARILLO, "amarillo", "10.00", "4.20", "3.78", true, 10);
        verificarDias(servicio, "3 días", REFERENCIA.plusDays(3), 3,
                EstadoLote.DISPONIBLE, NivelAlerta.ROJO, "rojo", "30.00", "4.20", "2.94", true, 10);
        verificarDias(servicio, "1 día", REFERENCIA.plusDays(1), 1,
                EstadoLote.DISPONIBLE, NivelAlerta.ROJO, "rojo", "30.00", "4.20", "2.94", true, 10);
        verificarDias(servicio, "0 días", REFERENCIA, 0,
                EstadoLote.VENCE_HOY, NivelAlerta.VENCE_HOY, null, null, "4.20", null, false, 10);
        verificarDias(servicio, "-3 días", REFERENCIA.plusDays(-3), -3,
                EstadoLote.VENCIDO, NivelAlerta.VENCIDO, null, null, "4.20", null, false, 10);

        verificarDias(servicio, "3 días, no perecible", REFERENCIA.plusDays(3), 3,
                EstadoLote.DISPONIBLE, NivelAlerta.ROJO, "rojo", "30.00", "4.20", "2.94", true, 10,
                "No Perecible");

        verificarPrecio(servicio, "redondeo 1.15 con 10 %", REFERENCIA.plusDays(7),
                new BigDecimal("1.15"), 7, EstadoLote.DISPONIBLE, NivelAlerta.AMARILLO, "amarillo",
                "10.00", "1.15", "1.04", true, 5);
        verificarPrecio(servicio, "redondeo 1.25 con 10 %", REFERENCIA.plusDays(4),
                new BigDecimal("1.25"), 4, EstadoLote.DISPONIBLE, NivelAlerta.AMARILLO, "amarillo",
                "10.00", "1.25", "1.13", true, 5);
        verificarPrecio(servicio, "redondeo 10.05 con 30 %", REFERENCIA.plusDays(3),
                new BigDecimal("10.05"), 3, EstadoLote.DISPONIBLE, NivelAlerta.ROJO, "rojo",
                "30.00", "10.05", "7.04", true, 5);

        verificarPrecio(servicio, "stock cero", REFERENCIA.plusDays(7), PRECIO, 7,
                EstadoLote.SIN_STOCK, NivelAlerta.AMARILLO, "amarillo", "10.00", "4.20", null, false, 0);
        verificarDias(servicio, "vence hoy con stock cero", REFERENCIA, 0,
                EstadoLote.VENCE_HOY, NivelAlerta.VENCE_HOY, null, null, "4.20", null, false, 0);
        verificarDias(servicio, "vencido con stock cero", REFERENCIA.plusDays(-3), -3,
                EstadoLote.VENCIDO, NivelAlerta.VENCIDO, null, null, "4.20", null, false, 0);

        verificarExcepcion("stock negativo", "La cantidad de unidades no puede ser negativa.", () ->
                servicio.evaluar(REFERENCIA.plusDays(8), REFERENCIA, PRECIO, -1, CATEGORIA));
        verificarExcepcion("precio negativo", "El precio regular no puede ser negativo.", () ->
                servicio.evaluar(REFERENCIA.plusDays(8), REFERENCIA, new BigDecimal("-4.20"), 5, CATEGORIA));
        verificarExcepcion("precio double negativo", "El precio regular no puede ser negativo.", () ->
                servicio.evaluar(REFERENCIA.plusDays(8), REFERENCIA, -4.20, 5, CATEGORIA));
        verificarExcepcion("precio nulo", "El precio regular es obligatorio.", () ->
                servicio.evaluar(REFERENCIA.plusDays(8), REFERENCIA, (BigDecimal) null, 5, CATEGORIA));
        verificarExcepcion("fecha de caducidad nula", "La fecha de caducidad es obligatoria.", () ->
                servicio.evaluar(null, REFERENCIA, PRECIO, 5, CATEGORIA));
        verificarExcepcion("fecha de referencia nula", "La fecha de referencia es obligatoria.", () ->
                servicio.evaluar(REFERENCIA.plusDays(8), null, PRECIO, 5, CATEGORIA));
        verificarExcepcion("fecha inválida", "La fecha es inválida:", () ->
                servicio.evaluar("2026-13-40", "2026-12-05", 4.20, 5, CATEGORIA));
        verificarExcepcion("fecha vacía", "La fecha es obligatoria.", () ->
                servicio.evaluar("  ", "2026-12-05", 4.20, 5, CATEGORIA));

        System.out.println();
        System.out.println("Resumen: aprobadas=" + aprobadas + " fallidas=" + fallidas);
        if (fallidas > 0) {
            System.exit(1);
        }
    }

    private static void verificarDias(
            ServicioReglasNegocio servicio,
            String caso,
            LocalDate caducidad,
            long dias,
            EstadoLote estado,
            NivelAlerta nivel,
            String color,
            String porcentaje,
            String precioRegular,
            String precioFinal,
            boolean ventaDisponible,
            int stock) {
        verificarDias(servicio, caso, caducidad, dias, estado, nivel, color, porcentaje,
                precioRegular, precioFinal, ventaDisponible, stock, CATEGORIA);
    }

    private static void verificarDias(
            ServicioReglasNegocio servicio,
            String caso,
            LocalDate caducidad,
            long dias,
            EstadoLote estado,
            NivelAlerta nivel,
            String color,
            String porcentaje,
            String precioRegular,
            String precioFinal,
            boolean ventaDisponible,
            int stock,
            String categoria) {
        EvaluacionLote obtenida = servicio.evaluar(caducidad, REFERENCIA, PRECIO, stock, categoria);
        comparar(caso, obtenida, dias, estado, nivel, color, porcentaje, precioRegular, precioFinal, ventaDisponible);
    }

    private static void verificarPrecio(
            ServicioReglasNegocio servicio,
            String caso,
            LocalDate caducidad,
            BigDecimal precio,
            long dias,
            EstadoLote estado,
            NivelAlerta nivel,
            String color,
            String porcentaje,
            String precioRegular,
            String precioFinal,
            boolean ventaDisponible,
            int stock) {
        EvaluacionLote obtenida = servicio.evaluar(caducidad, REFERENCIA, precio, stock, CATEGORIA);
        comparar(caso, obtenida, dias, estado, nivel, color, porcentaje, precioRegular, precioFinal, ventaDisponible);
    }

    private static void comparar(
            String caso,
            EvaluacionLote obtenida,
            long dias,
            EstadoLote estado,
            NivelAlerta nivel,
            String color,
            String porcentaje,
            String precioRegular,
            String precioFinal,
            boolean ventaDisponible) {
        String esperado = texto(dias, estado, nivel, color, porcentaje, precioRegular, precioFinal, ventaDisponible);
        String real = texto(obtenida);
        boolean ok = obtenida.diasRestantes() == dias
                && obtenida.estado() == estado
                && obtenida.nivel() == nivel
                && iguales(obtenida.color(), color)
                && dinero(obtenida.porcentajeDescuento(), porcentaje)
                && dinero(obtenida.precioRegular(), precioRegular)
                && dinero(obtenida.precioFinal(), precioFinal)
                && obtenida.ventaDisponible() == ventaDisponible
                && escalaDos(obtenida.precioRegular())
                && (precioFinal == null || escalaDos(obtenida.precioFinal()));
        if (ok) {
            aprobar(caso, esperado, real);
        } else {
            fallar(caso, esperado, real);
        }
    }

    private static void verificarExcepcion(String caso, String fragmento, Runnable accion) {
        String esperado = "IllegalArgumentException: " + fragmento;
        try {
            accion.run();
            fallar(caso, esperado, "no se lanzó ninguna excepción");
        } catch (IllegalArgumentException e) {
            String obtenido = e.getClass().getSimpleName() + ": " + e.getMessage();
            if (e.getMessage() != null && e.getMessage().contains(fragmento)) {
                aprobar(caso, esperado, obtenido);
            } else {
                fallar(caso, esperado, obtenido);
            }
        } catch (RuntimeException e) {
            fallar(caso, esperado, e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    private static boolean dinero(BigDecimal obtenido, String esperado) {
        if (esperado == null) {
            return obtenido == null;
        }
        return obtenido != null && obtenido.compareTo(new BigDecimal(esperado)) == 0;
    }

    private static boolean escalaDos(BigDecimal valor) {
        return valor != null && valor.scale() == 2;
    }

    private static boolean iguales(String obtenido, String esperado) {
        return esperado == null ? obtenido == null : esperado.equals(obtenido);
    }

    private static String texto(EvaluacionLote evaluacion) {
        return texto(
                evaluacion.diasRestantes(),
                evaluacion.estado(),
                evaluacion.nivel(),
                evaluacion.color(),
                numero(evaluacion.porcentajeDescuento()),
                numero(evaluacion.precioRegular()),
                numero(evaluacion.precioFinal()),
                evaluacion.ventaDisponible());
    }

    private static String texto(
            long dias,
            EstadoLote estado,
            NivelAlerta nivel,
            String color,
            String porcentaje,
            String precioRegular,
            String precioFinal,
            boolean ventaDisponible) {
        return "dias=" + dias
                + ", estado=" + estado
                + ", nivel=" + nivel
                + ", color=" + mostrar(color)
                + ", porcentaje=" + mostrar(porcentaje)
                + ", precioRegular=" + mostrar(precioRegular)
                + ", precioFinal=" + mostrar(precioFinal)
                + ", ventaDisponible=" + ventaDisponible;
    }

    private static String numero(BigDecimal valor) {
        return valor == null ? null : valor.toPlainString();
    }

    private static String mostrar(String valor) {
        return valor == null ? "null" : valor;
    }

    private static void aprobar(String caso, String esperado, String obtenido) {
        aprobadas++;
        System.out.println("[APROBADA] " + caso);
        System.out.println("  esperado: " + esperado);
        System.out.println("  obtenido: " + obtenido);
    }

    private static void fallar(String caso, String esperado, String obtenido) {
        fallidas++;
        System.out.println("[FALLIDA] " + caso);
        System.out.println("  esperado: " + esperado);
        System.out.println("  obtenido: " + obtenido);
    }
}
