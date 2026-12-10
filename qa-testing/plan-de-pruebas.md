# Plan de pruebas — logística Tiendas Mass

Matriz de casos para el control de mercadería en tienda: vencimiento, descuento escalonado, stock y calidad de los datos de precio y fecha. Los identificadores coinciden con `test-integracion.js`.

Fecha de referencia de toda la matriz: **2026-12-02**. Los días para vencer se cuentan en fecha calendario (sin hora): `fechaVencimiento − fecha de referencia`.

## Alcance

- Bloqueo de productos ya vencidos.
- Descuento escalonado de productos próximos a vencer.
- Stock en cero y stock negativo.
- Precios negativos, en cero o con más de dos decimales.
- Fechas inválidas, vacías, en formato distinto al contrato o incoherentes entre elaboración y vencimiento.
- Catálogo de lácteos, abarrotes y panadería.

## Regla de descuento (contrato QA)

El porcentaje depende solo de los días que faltan para vencer. La categoría no cambia el tramo. El precio final se expresa en soles con dos decimales:

`Math.round(precio * (100 − porcentaje)) / 100`

| Días para vencer | Estado | Descuento | ¿Se puede vender? |
| --- | --- | --- | --- |
| 8 o más | `vigente` | 0 % | Sí, si el stock es mayor que 0 y el dato es válido |
| 4 a 7 | `proximo` | 20 % | Sí, con las mismas condiciones |
| 2 a 3 | `proximo` | 40 % | Sí, con las mismas condiciones |
| 1 | `proximo` | 50 % | Sí, con las mismas condiciones |
| 0 (vence ese día) | `vence_hoy` | 60 % | Sí, solo durante la fecha de referencia |
| Menor que 0 | `vencido` | no aplica | No. Queda bloqueado y el precio final no se publica |

Si el precio, el stock o la fecha son inválidos, el estado es `invalido`: no hay descuento ni precio final.

Stock en cero con el resto de datos válidos: el tramo de descuento puede calcularse para el registro, pero `disponible` es falso y el producto no entra a la consulta de vendibles.

## Resultado que debe devolver el cálculo

`calcularDescuento(producto, fechaReferencia)` devuelve:

| Campo | Significado |
| --- | --- |
| `ok` | `true` cuando el precio, el stock y las fechas pasan la validación |
| `bloqueado` | `true` si está vencido |
| `disponible` | `true` solo si se puede vender hoy |
| `porcentaje` | 0, 20, 40, 50 o 60. En vencido o inválido queda en 0 |
| `precioFinal` | Precio ya descontado, o `null` si no se publica |
| `diasParaVencer` | Entero, o `null` si la fecha no se pudo leer |
| `estado` | `vigente`, `proximo`, `vence_hoy`, `vencido` o `invalido` |
| `motivos` | Lista de códigos de la tabla de motivos |

Motivos del cálculo: `vencido`, `agotado`, `precio_invalido`, `stock_invalido`, `fecha_invalida`, `fecha_incoherente`. Si hay más de uno, el orden no importa.

## Contrato del catálogo

| Función | Contrato |
| --- | --- |
| `catalogo.validar(producto)` | `{ ok, errores }` con los códigos de motivo cuando el alta no es aceptable |
| `catalogo.registrar(producto)` | `{ ok, errores }`. Rechaza un SKU que ya existe |
| `catalogo.buscar(sku)` | `{ ok, errores, producto }`. `producto` es `null` si el SKU no está |
| `catalogo.consultarVendibles(fechaReferencia, productos)` | Arreglo solo con ítems `disponible: true` para esa fecha |

Errores de catálogo, además de los motivos de cálculo que correspondan: `sku_duplicado`, `sku_inexistente`, `sku_obligatorio`, `categoria_invalida`.

## Datos de ejemplo

Precios en soles. Estos SKU son la base de los casos; el archivo de pruebas arma variantes cambiando un campo.

| SKU | Producto | Categoría | Precio | Stock | Elaboración | Vencimiento |
| --- | --- | --- | --- | --- | --- | --- |
| LAC-GL-400 | Leche evaporada entera 400 g | lacteos | 4.50 | 48 | 2026-10-01 | 2027-04-01 |
| LAC-YG-1L | Yogurt bebible fresa 1 L | lacteos | 6.90 | 24 | 2026-11-20 | 2026-12-06 |
| LAC-QS-500 | Queso fresco 500 g | lacteos | 12.90 | 10 | 2026-11-25 | 2026-12-01 |
| ABA-AR-5K | Arroz extra 5 kg | abarrotes | 18.90 | 30 | 2026-06-01 | 2027-06-01 |
| ABA-AC-1L | Aceite vegetal 1 L | abarrotes | 9.50 | 0 | 2026-08-15 | 2027-02-15 |
| ABA-FI-500 | Fideos spaghetti 500 g | abarrotes | 3.20 | 80 | 2026-07-01 | 2026-12-05 |
| ABA-AZ-1K | Azúcar rubia 1 kg | abarrotes | 4.10 | 15 | 2026-05-01 | 2026-12-02 |
| PAN-FR-UN | Pan francés unidad | panaderia | 0.50 | 120 | 2026-12-02 | 2026-12-03 |
| PAN-CI-UN | Pan ciabatta | panaderia | 3.50 | 40 | 2026-12-01 | 2026-12-09 |
| PAN-TV-POR | Torta de vainilla porción | panaderia | 8.00 | 6 | 2026-11-28 | 2026-11-30 |

## Matriz

Prioridad: A bloquea salida a tienda, B altera precio o disponibilidad, C es catálogo y bordes de formato.

### Productos ya vencidos

| ID | Escenario | Entrada | Resultado esperado | Pri. |
| --- | --- | --- | --- | --- |
| VEN-01 | Lácteo vencido el día anterior | LAC-QS-500, vence 2026-12-01, stock 10, precio 12.90 | `ok` verdadero, `bloqueado` verdadero, `disponible` falso, `estado` `vencido`, `porcentaje` 0, `precioFinal` null, `diasParaVencer` −1, motivo `vencido` | A |
| VEN-02 | Abarrote que venció hace un día, frontera | Arroz a 18.90 con vencimiento 2026-12-01 y stock 30 | Igual que VEN-01 con `diasParaVencer` −1. No se aplica 60 % | A |
| VEN-03 | Panadería vencida con stock alto | PAN-TV-POR, vence 2026-11-30, stock 6, precio 8.00 | Bloqueado, `diasParaVencer` −2, precio final null. El stock no habilita la venta | A |
| VEN-04 | Vencido y además agotado | Queso con vencimiento 2026-12-01 y stock 0 | Bloqueado, no disponible, motivos `vencido` y `agotado`, precio final null | A |
| VEN-05 | Vencido muy antiguo | Leche con vencimiento 2025-01-01 y stock 4 | Bloqueado, `diasParaVencer` negativo, sin descuento publicado | A |

### Próximos a vencer y descuento escalonado

| ID | Escenario | Entrada | Resultado esperado | Pri. |
| --- | --- | --- | --- | --- |
| PRX-01 | Límite alto del tramo 20 % | PAN-CI-UN, vence 2026-12-09 (7 días), precio 3.50 | `proximo`, 20 %, precio final 2.80, disponible | A |
| PRX-02 | Límite bajo del tramo 20 % | Yogurt LAC-YG-1L, vence 2026-12-06 (4 días), precio 6.90 | `proximo`, 20 %, precio final 5.52, disponible | A |
| PRX-03 | Tramo 40 %, 3 días | ABA-FI-500, vence 2026-12-05, precio 3.20 | `proximo`, 40 %, precio final 1.92, disponible | A |
| PRX-04 | Tramo 40 %, 2 días | Leche a 4.50 con vencimiento 2026-12-04 | `proximo`, 40 %, precio final 2.70, disponible | A |
| PRX-05 | Tramo 50 %, vence mañana | PAN-FR-UN, vence 2026-12-03, precio 0.50 | `proximo`, 50 %, precio final 0.25, disponible | A |
| PRX-06 | Vence el día de referencia | ABA-AZ-1K, vence 2026-12-02, precio 4.10 | `vence_hoy`, 60 %, precio final 1.64, disponible, no bloqueado | A |
| PRX-07 | Primer día sin descuento | Leche a 4.50 con vencimiento 2026-12-10 (8 días) | `vigente`, 0 %, precio final 4.50, disponible | A |
| PRX-08 | Vigencia larga | LAC-GL-400, vence 2027-04-01, precio 4.50, stock 48 | `vigente`, 0 %, precio final 4.50, disponible | B |
| PRX-09 | La categoría no cambia el tramo | El mismo vencimiento 2026-12-06 y precio 6.90 en lacteos, abarrotes y panaderia | Los tres quedan en 20 % y precio final 5.52 | A |
| PRX-10 | Redondeo a céntimos | Precio 10.03, vence en 4 días (20 %) | Precio final 8.02 (`Math.round(10.03 * 80) / 100`) | B |
| PRX-11 | Próximo a vencer con stock 1 | Arroz a 18.90, vence 2026-12-06, stock 1 | 20 %, precio final 15.12, disponible | B |

### Stock en cero

| ID | Escenario | Entrada | Resultado esperado | Pri. |
| --- | --- | --- | --- | --- |
| STK-01 | Vigente agotado | ABA-AC-1L, precio 9.50, stock 0, vence 2027-02-15 | `ok` verdadero, `disponible` falso, motivo `agotado`, `estado` `vigente`, 0 %, precio final 9.50 conservado en el registro y excluido de vendibles | A |
| STK-02 | Próximo a vencer y agotado | Fideos a 3.20, vence 2026-12-05, stock 0 | 40 % calculado, precio final 1.92, `disponible` falso, motivo `agotado`. No se ofrece en góndola | A |
| STK-03 | Frontera de una unidad | Aceite a 9.50, stock 1, vence 2027-02-15 | Disponible, 0 %, precio final 9.50, sin motivo `agotado` | B |
| STK-04 | Stock negativo | Pan francés a 0.50 con stock −3 y fecha válida | `ok` falso, `estado` `invalido`, no disponible, precio final null, motivo `stock_invalido` | A |
| STK-05 | Agotado el día que vence | Azúcar a 4.10, vence 2026-12-02, stock 0 | 60 % en el registro, precio final 1.64, no disponible, motivo `agotado` | A |

### Precios negativos e inválidos

| ID | Escenario | Entrada | Resultado esperado | Pri. |
| --- | --- | --- | --- | --- |
| PRE-01 | Precio apenas bajo cero | Leche con precio −0.01, stock 10, vence 2027-04-01 | Inválido, precio final null, motivo `precio_invalido`. No se calcula descuento | A |
| PRE-02 | Precio negativo de lácteo próximo a vencer | Yogurt con precio −6.90 y vencimiento 2026-12-06 | Inválido por precio. El tramo del 20 % no se aplica | A |
| PRE-03 | Precio cero | Arroz con precio 0, stock 30, fecha vigente | Inválido, motivo `precio_invalido`, precio final null | A |
| PRE-04 | Precio mínimo aceptado | Pan con precio 0.10, stock 8, vence 2026-12-03 | Válido, 50 %, precio final 0.05, disponible | B |
| PRE-05 | Más de dos decimales | Aceite con precio 9.505, stock 4, fecha vigente | Inválido, motivo `precio_invalido` | B |
| PRE-06 | Precio no numérico | Fideos con precio `"3.20"`, stock 10, fecha vigente | Inválido, motivo `precio_invalido` | B |

### Fechas inválidas

| ID | Escenario | Entrada | Resultado esperado | Pri. |
| --- | --- | --- | --- | --- |
| FEC-01 | Vencimiento nulo | Leche con `fechaVencimiento` null | Inválido, `diasParaVencer` null, motivo `fecha_invalida`, precio final null | A |
| FEC-02 | Vencimiento vacío | Aceite con vencimiento `""` | Inválido, motivo `fecha_invalida` | A |
| FEC-03 | Día imposible | Yogurt con vencimiento `2026-02-31` | Inválido, motivo `fecha_invalida`. No se interpreta como 3 de marzo | A |
| FEC-04 | Mes imposible | Arroz con vencimiento `2026-13-01` | Inválido, motivo `fecha_invalida` | A |
| FEC-05 | Formato distinto de ISO `AAAA-MM-DD` | Fideos con vencimiento `02/12/2026` | Inválido, motivo `fecha_invalida` | A |
| FEC-06 | Vencimiento anterior a la elaboración | Queso elaborado 2026-12-10 y vence 2026-12-01 | Inválido, motivo `fecha_incoherente`, sin tratarlo como vencido vendible ni con descuento | A |
| FEC-07 | Elaboración en el futuro | Pan elaborado 2026-12-20 y vence 2026-12-22, referencia 2026-12-02 | Inválido, motivo `fecha_incoherente` | B |
| FEC-08 | Fecha con hora | Azúcar con vencimiento `2026-12-02T23:59:00` | Inválido, motivo `fecha_invalida`. El contrato es solo fecha | B |

### Catálogo

| ID | Escenario | Entrada | Resultado esperado | Pri. |
| --- | --- | --- | --- | --- |
| CAT-01 | Alta de un producto válido de cada categoría | LAC-GL-400, ABA-AR-5K y PAN-FR-UN | `validar` con `ok` verdadero y `errores` vacío en los tres | A |
| CAT-02 | SKU duplicado | Dos altas con SKU `ABA-AR-5K` | La segunda alta no entra. Error `sku_duplicado` | A |
| CAT-03 | SKU que no existe | Consulta `SKU-NO-EXISTE` | Sin producto. Error `sku_inexistente` | B |
| CAT-04 | Categoría fuera del surtido de esta matriz | Gaseosa categoría `bebidas`, precio 3.50, stock 10, fecha vigente | `validar` rechaza con `categoria_invalida` | B |
| CAT-05 | Falta un campo obligatorio | Panadería sin `sku` | Rechazado con `sku_obligatorio` | B |
| CAT-06 | Vendibles del día | Catálogo de ejemplo completo, fecha 2026-12-02 | Entran los próximos y vigentes con stock mayor que 0: LAC-GL-400, LAC-YG-1L, ABA-AR-5K, ABA-FI-500, ABA-AZ-1K, PAN-FR-UN, PAN-CI-UN. Quedan fuera LAC-QS-500 y PAN-TV-POR (vencidos) y ABA-AC-1L (stock 0) | A |

### Combinaciones de integración

| ID | Escenario | Entrada | Resultado esperado | Pri. |
| --- | --- | --- | --- | --- |
| INT-01 | Alta y luego descuento | Registrar LAC-YG-1L y calcular con fecha 2026-12-02 | El catálogo lo acepta y el cálculo devuelve 20 % y precio final 5.52 | A |
| INT-02 | Vencido no aparece como vendible | Registrar PAN-TV-POR y LAC-QS-500 junto con LAC-GL-400 | `consultarVendibles` incluye solo LAC-GL-400 | A |
| INT-03 | Precio negativo no se inserta | Intentar alta de queso a −12.90 | `validar` devuelve `precio_invalido` y el SKU no queda consultable | A |
| INT-04 | Fecha inválida no recibe descuento | Yogurt `2026-02-31` pasado a `calcularDescuento` y a `validar` | Ambos lo rechazan con `fecha_invalida` y el precio 6.90 no se rebaja | A |

## Criterios de cierre

- Los 45 casos de esta matriz tienen resultado en `test-integracion.js`.
- Ningún caso de prioridad A queda en fallo.
- Un producto vencido no obtiene precio final ni entra a vendibles.
- Los cinco tramos (0, 20, 40, 50 y 60) quedan cubiertos, incluidos los límites de 8, 7, 4, 3, 2, 1 y 0 días.
- Stock 0, stock −1 (representado por −3), precio negativo y fecha imposible quedan rechazados o fuera de góndola según la columna de resultado.

## Ejecución

```bash
node qa-testing/test-integracion.js
```

Con el código del equipo aún ausente, los casos de integración quedan en pendiente y el proceso termina en 0 si los datos de ejemplo cumplen el contrato. Para exigir la conexión:

```bash
set MASS_QA_ESTRICTO=1
node qa-testing/test-integracion.js
```

En PowerShell: `$env:MASS_QA_ESTRICTO=1; node qa-testing/test-integracion.js`
