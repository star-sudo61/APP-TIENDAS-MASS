# Informe de pruebas de integración — Tiendas Mass

Plantilla de cierre de la fase QA de logística. Los estados de la tabla salen de `casos-limite.js`. Un caso pasa a **Aprobado** solo cuando esa corrida lo marca `ok`. Mientras el cálculo o el catálogo no estén conectados, el estado permanece **Pendiente**.

| Campo | Valor |
| --- | --- |
| Proyecto | APP Tiendas Mass — logística de tienda |
| Fase | QA de integración |
| Fecha del informe | _Completar_ |
| Fecha de referencia de los datos | 2026-12-02 |
| Ejecutor | _Completar_ |
| Ambiente | _Completar (local / QA / preproducción)_ |
| Build o commit | _Completar_ |
| Pruebas ejecutadas | `node qa-testing/casos-limite.js` |

## Resumen

| Grupo | Casos | Aprobados | Pendientes |
| --- | --- | --- | --- |
| Vence hoy (0 días) | 4 | 0 | 4 |
| Ya vencidos (días negativos) | 5 | 0 | 5 |
| Stock en cero | 3 | 0 | 3 |
| Precio 0 o negativo | 4 | 0 | 4 |
| Fecha con formato inválido | 8 | 0 | 8 |
| **Total** | **24** | **0** | **24** |

Dictamen de esta plantilla: **Pendiente de integración**. Se actualiza el dictamen a aprobado cuando los 24 casos estén en Aprobado y el checklist de las tres capas esté marcado.

## Resultados

Estado permitido: **Aprobado** o **Pendiente**.

| Caso | Entrada | Resultado esperado | Estado |
| --- | --- | --- | --- |
| LIM-HOY-01 | Azúcar ABA-AZ-1K, precio 4.10, stock 15, vence 2026-12-02 | Disponible, no bloqueado, estado `vence_hoy`, 60 %, precio final 1.64, 0 días | Pendiente |
| LIM-HOY-02 | Leche a 4.50, stock 48, vence 2026-12-02 | Disponible, no bloqueado, 60 %, precio final 1.80, 0 días | Pendiente |
| LIM-HOY-03 | Pan francés a 0.50, stock 120, vence 2026-12-02 | Disponible, no bloqueado, 60 %, precio final 0.20, 0 días | Pendiente |
| LIM-HOY-04 | Azúcar a 4.10, vence 2026-12-02, stock 0 | 60 % en el registro, no disponible, motivo `agotado`, no bloqueado | Pendiente |
| LIM-VEN-01 | Queso LAC-QS-500, precio 12.90, stock 10, vence 2026-12-01 | Bloqueado para la venta, precio final null, estado `vencido`, −1 día | Pendiente |
| LIM-VEN-02 | Torta PAN-TV-POR, precio 8.00, stock 6, vence 2026-11-30 | Bloqueado, precio final null, estado `vencido`, −2 días | Pendiente |
| LIM-VEN-03 | Leche a 4.50, stock 4, vence 2025-01-01 | Bloqueado, precio final null, estado `vencido`, −700 días | Pendiente |
| LIM-VEN-04 | Queso vencido el 2026-12-01 con stock 0 | Bloqueado, precio final null, motivos `vencido` y `agotado` | Pendiente |
| LIM-VEN-05 | Lote: queso vencido, torta vencida y leche vigente LAC-GL-400 | `consultarVendibles` devuelve solo LAC-GL-400 | Pendiente |
| LIM-STK-01 | Aceite ABA-AC-1L, precio 9.50, stock 0, vence 2027-02-15 | No disponible, motivo `agotado`, estado `vigente`, precio final 9.50 | Pendiente |
| LIM-STK-02 | Fideos a 3.20, vence 2026-12-05, stock 0 | No disponible, 40 %, precio final 1.92, motivo `agotado` | Pendiente |
| LIM-STK-03 | Aceite a 9.50, stock 1, vence 2027-02-15 | Disponible, 0 %, precio final 9.50, sin motivo `agotado` | Pendiente |
| LIM-PRE-01 | Arroz a precio 0, stock 30, vence 2027-06-01 | Estado `invalido`, precio final null, motivo `precio_invalido` | Pendiente |
| LIM-PRE-02 | Leche a precio −0.01, stock 48, vence 2027-04-01 | Estado `invalido`, precio final null, motivo `precio_invalido` | Pendiente |
| LIM-PRE-03 | Yogurt a precio −6.90, vence 2026-12-06 | Estado `invalido`. El tramo de 20 % no se aplica | Pendiente |
| LIM-PRE-04 | Alta de queso SKU LAC-QS-NEG a precio −12.90 | `validar` y `registrar` rechazan con `precio_invalido`. `buscar` no devuelve producto | Pendiente |
| LIM-FEC-01 | Leche con `fechaVencimiento` null | Estado `invalido`, `diasParaVencer` null, motivo `fecha_invalida` | Pendiente |
| LIM-FEC-02 | Aceite con vencimiento `""` | Estado `invalido`, motivo `fecha_invalida` | Pendiente |
| LIM-FEC-03 | Yogurt con vencimiento `2026-02-31` | Estado `invalido`, motivo `fecha_invalida`. No se interpreta como 3 de marzo | Pendiente |
| LIM-FEC-04 | Arroz con vencimiento `2026-13-01` | Estado `invalido`, motivo `fecha_invalida` | Pendiente |
| LIM-FEC-05 | Fideos con vencimiento `02/12/2026` | Estado `invalido`, motivo `fecha_invalida` | Pendiente |
| LIM-FEC-06 | Azúcar con vencimiento `2026-12-02T23:59:00` | Estado `invalido`, motivo `fecha_invalida` | Pendiente |
| LIM-FEC-07 | Pan francés con vencimiento `02-12-2026` | Estado `invalido`, motivo `fecha_invalida` | Pendiente |
| LIM-FEC-08 | Arroz con vencimiento `2026-12-2` | Estado `invalido`, motivo `fecha_invalida` | Pendiente |

## Checklist de integración

Marcar cada ítem cuando la capa y el caso indicado dan el mismo resultado. La fecha de negocio de las tres capas es 2026-12-02 durante esta fase.

### Frontend

- [ ] La góndola muestra el azúcar, la leche y el pan que vencen hoy con 60 % (LIM-HOY-01, LIM-HOY-02, LIM-HOY-03) y permite venderlos.
- [ ] Un producto con días negativos no tiene botón de venta y no muestra precio final (LIM-VEN-01, LIM-VEN-02, LIM-VEN-03).
- [ ] Stock 0 se presenta como agotado y no se puede agregar al pedido (LIM-STK-01, LIM-HOY-04).
- [ ] El formulario de alta impide enviar precio 0 o negativo y muestra `precio_invalido` (LIM-PRE-01, LIM-PRE-02, LIM-PRE-04).
- [ ] El campo de vencimiento acepta solo `AAAA-MM-DD` y conserva el texto inválido visible para corregirlo (LIM-FEC-05, LIM-FEC-07, LIM-FEC-08).
- [ ] Los mensajes de pantalla usan los mismos códigos que el backend: `vencido`, `agotado`, `precio_invalido`, `fecha_invalida`.

### Backend

- [ ] `calcularDescuento` distingue 0 días (`vence_hoy`, vendible, 60 %) de un día negativo (`vencido`, `bloqueado: true`, precio final null).
- [ ] `consultarVendibles` excluye el queso y la torta vencidos y conserva la leche vigente (LIM-VEN-05).
- [ ] Stock 0 deja `disponible` en falso. Con una unidad, el aceite queda disponible (LIM-STK-01, LIM-STK-03).
- [ ] Precio 0, −0.01 y −6.90 responden `ok: false`, estado `invalido` y motivo `precio_invalido`, sin porcentaje de vencimiento (LIM-PRE-01 a LIM-PRE-03).
- [ ] `validar` y `registrar` rechazan el alta con precio negativo, y `buscar` no la devuelve (LIM-PRE-04).
- [ ] Null, cadena vacía, día imposible, mes imposible, `DD/MM/AAAA`, fecha con hora, `DD-MM-AAAA` y día sin cero responden `fecha_invalida` y `diasParaVencer: null` (LIM-FEC-01 a LIM-FEC-08).

### Base de datos

- [ ] `fecha_vencimiento` se guarda como fecha de calendario, sin hora, en el formato `AAAA-MM-DD`.
- [ ] Una fecha inválida no se persiste ni se normaliza (LIM-FEC-03 no queda como 2026-03-03).
- [ ] `precio` no admite 0 ni valores negativos; el alta de LAC-QS-NEG no deja fila (LIM-PRE-04).
- [ ] `stock` en 0 queda almacenado y la consulta de vendibles no lo devuelve (LIM-STK-01).
- [ ] El SKU es único. Reintentar el alta del mismo SKU no duplica la fila.
- [ ] El producto con `bloqueado` por vencimiento permanece en el inventario y queda fuera de la consulta de venta (LIM-VEN-01, LIM-VEN-05).
- [ ] Si `validar` falla, la transacción de alta termina sin fila nueva.

### Acuerdo entre capas

- [ ] Frontend, backend y base de datos usan la misma fecha de referencia al evaluar 0 días y días negativos.
- [ ] El precio mostrado en pantalla coincide con `precioFinal` del backend y con el valor leído de base de datos.
- [ ] Un vencido bloqueado en backend no aparece en la góndola aunque la fila siga existiendo en la base.
- [ ] Los 24 casos de este informe tienen el mismo estado en la corrida de `casos-limite.js` y en esta tabla.

## Incidencias

Completar solo si un caso no puede pasar a Aprobado. Si no hay incidencias, dejar la tabla vacía.

| ID | Caso | Capa | Descripción | Severidad |
| --- | --- | --- | --- | --- |
| | | Frontend / Backend / Base de datos | | Alta / Media / Baja |

## Conclusión

_Completar al cerrar la corrida. Indicar cuántos casos quedaron Aprobados, cuántos Pendientes y si el checklist de las tres capas está completo._

## Aprobación

| Rol | Nombre | Fecha | Firma |
| --- | --- | --- | --- |
| QA | | | |
| Backend | | | |
| Frontend | | | |
| Base de datos | | | |
