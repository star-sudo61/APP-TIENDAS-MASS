# Módulo Backend — APP-TIENDAS-MASS

**Responsable:** Diana Leon Pimentel  
**Área:** Backend y reglas de negocio  
**Rama:** feature/back-end-logic  
**Lenguaje:** Java 17  
**Herramientas:** Cursor, Git y GitHub.

## 1. Objetivo

Desarrollar un módulo de reglas de negocio que permita calcular los días restantes hasta el vencimiento de los productos, generar alertas y aplicar descuentos automáticos por lote, contribuyendo a reducir las pérdidas de inventario.

## 2. Estructura del módulo

El código fuente se encuentra en:

`src/main/java/pe/tiendasmass/negocio/`

| Clase | Función |
|---|---|
| CalculadoraVencimiento | Calcula los días restantes hasta la caducidad. |
| NivelAlerta | Clasifica los lotes según su proximidad al vencimiento. |
| EstadoLote | Determina la situación comercial del lote. |
| DatosLote | Recibe los datos necesarios para la evaluación. |
| PoliticaDescuento | Gestiona los porcentajes y rangos de descuento. |
| EvaluacionLote | Contiene los resultados de la evaluación. |
| ServicioReglasNegocio | Centraliza la aplicación de las reglas de negocio. |

## 3. Reglas de negocio provisionales

| Días restantes | Alerta | Descuento | Venta |
|---|---|---|---|
| 8 o más | Verde | 0 % | Disponible |
| 4 a 7 | Amarillo | 10 % | Disponible |
| 1 a 3 | Rojo | 30 % | Disponible |
| 0 | Vence hoy | No aplica | Bloqueada |
| Menos de 0 | Vencido | No aplica | Bloqueada |

Los lotes sin stock tampoco estarán disponibles para la venta. Se rechazan precios negativos, cantidades negativas y fechas inválidas o nulas.

Los porcentajes son configurables y constituyen una propuesta académica pendiente de aprobación grupal, no una política comercial oficial de tiendas Mass.

## 4. Cálculos empleados

Días restantes = Fecha de caducidad - Fecha de referencia.

Precio final = Precio regular × (1 - Porcentaje de descuento / 100).

Se utiliza LocalDate para gestionar las fechas y BigDecimal para calcular los precios, con redondeo HALF_UP a dos decimales.

La fecha del sistema utiliza la zona horaria America/Lima.

## 5. Pruebas de funcionamiento

Las pruebas se encuentran en:

`src/test/java/pe/tiendasmass/negocio/PruebasReglasNegocio.java`

Se utilizó como fecha de referencia el 5 de diciembre de 2026 y Microsoft OpenJDK 17.0.21.1.

Resultados reportados por la ejecución en Cursor:

- Pruebas ejecutadas: 23.
- Pruebas exitosas: 23.
- Pruebas fallidas: 0.
- Porcentaje de aprobación: 100 %.

### Ejemplo de resultados

| Días restantes | Precio regular | Descuento | Precio final |
|---|---|---|---|
| 15 | S/ 4.20 | 0 % | S/ 4.20 |
| 7 | S/ 4.20 | 10 % | S/ 3.78 |
| 3 | S/ 4.20 | 30 % | S/ 2.94 |
| 0 | S/ 4.20 | No aplica | Venta bloqueada |
| -3 | S/ 4.20 | No aplica | Venta bloqueada |

## 6. Compilación y ejecución

Desde la raíz del repositorio, utilizando CMD y Java 17:

Compilar el módulo:

`javac -encoding UTF-8 -d out src\main\java\pe\tiendasmass\negocio\*.java`

Compilar las pruebas:

`javac -encoding UTF-8 -cp out -d out src\test\java\pe\tiendasmass\negocio\PruebasReglasNegocio.java`

Ejecutar las pruebas:

`java -cp out pe.tiendasmass.negocio.PruebasReglasNegocio`

Los archivos compilados no deben incorporarse al repositorio.

## 7. Integración con los demás módulos

El backend se desarrolló de manera independiente para evitar modificaciones en la base de datos y en el frontend.

Durante la integración, los datos provenientes de LoteConProducto deberán convertirse en DatosLote para ser procesados mediante ServicioReglasNegocio.

El frontend podrá utilizar los resultados de EvaluacionLote para mostrar las alertas, los descuentos, los precios finales y la disponibilidad de venta.

Los valores derivados se calculan dinámicamente, sin modificar ni duplicar las tablas de la base de datos.

## 8. Conclusión

El módulo backend fue implementado mediante Cursor y validado mediante 23 pruebas exitosas. Se encuentra preparado para la siguiente etapa de integración con el catálogo y la interfaz gráfica, quedando pendiente la aprobación grupal de las políticas de descuento y las pruebas del sistema integrado.