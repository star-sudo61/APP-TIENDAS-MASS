# Datos del catálogo e inventario

Base SQLite del catálogo de tiendas: `data/tiendas_mass.db`.

La carga inicial sale de dos archivos:

- `data/productos_peru.csv` — 70 productos
- `data/lotes_inventario.csv` — 216 lotes

Un producto tiene muchos lotes. `lotes.sku` apunta a `productos.sku`.

## Tabla `productos`

Clave primaria: `sku`.

| Campo | Tipo | Regla | Descripción |
| --- | --- | --- | --- |
| `sku` | TEXT | clave primaria | Código del producto. En la carga inicial usa el formato `SKU-1001` … `SKU-1070`. |
| `nombre` | TEXT | obligatorio | Nombre comercial, por ejemplo `Leche Evaporada Gloria Azul 400g`. |
| `categoria` | TEXT | obligatorio | `Perecible` o `No Perecible`. |
| `precio_regular` | REAL | obligatorio, mayor o igual que 0 | Precio de lista en soles (PEN), sin IGV desglosado. |

## Tabla `lotes`

Clave primaria: `lote_id`. Clave foránea: `sku` → `productos.sku`.

| Campo | Tipo | Regla | Descripción |
| --- | --- | --- | --- |
| `lote_id` | TEXT | clave primaria | Identificador del lote. En la carga inicial usa el formato `LOT-0001` … `LOT-0216`. |
| `sku` | TEXT | obligatorio, clave foránea | Producto al que pertenece el lote. Debe existir en `productos`. |
| `cantidad_unidades` | INTEGER | obligatorio, mayor o igual que 0 | Unidades recibidas en ese lote. |
| `fecha_ingreso` | TEXT | obligatorio, `AAAA-MM-DD` | Fecha de ingreso del lote a la tienda. |
| `fecha_caducidad` | TEXT | obligatorio, `AAAA-MM-DD` | Fecha de vencimiento del lote. |

Hay un índice en `lotes.sku` y otro en `productos.categoria`.

Las claves foráneas se activan en cada conexión (`PRAGMA foreign_keys = ON`).

## Módulos

Código en `src/main/java/pe/tiendasmass/datos/`:

- `CargarDatos` — importa los CSV. Si el `sku` o el `lote_id` ya existe, esa fila se omite y no se duplica.
- `ConsultasInventario` — `listarLotes()` une cada lote con su producto; `filtrarPorCategoria(categoria)` restringe esa unión; `registrarLote(...)` inserta un lote nuevo y rechaza un `lote_id` repetido o un `sku` inexistente.

El proyecto usa Java y el driver `lib/sqlite-jdbc-3.54.1.0.jar`. Desde la raíz del repositorio:

```powershell
javac -encoding UTF-8 -cp lib\sqlite-jdbc-3.54.1.0.jar -d out src\main\java\pe\tiendasmass\datos\*.java
java --enable-native-access=ALL-UNNAMED -cp "out;lib\sqlite-jdbc-3.54.1.0.jar" pe.tiendasmass.datos.CargarDatos
```

Argumentos opcionales, en este orden: ruta del CSV de productos, ruta del CSV de lotes y ruta del archivo SQLite.

## Normalización de la Base de Datos (1FN, 2FN y 3FN)

El esquema está en tercera forma normal. Las dependencias funcionales son:

- `productos`: `sku → nombre`, `sku → categoria`, `sku → precio_regular`
- `lotes`: `lote_id → sku`, `lote_id → cantidad_unidades`, `lote_id → fecha_ingreso`, `lote_id → fecha_caducidad`

`sku` y `lote_id` son claves candidatas de un solo atributo. No hay otra clave candidata.

### Primera forma normal (1FN)

Una relación está en 1FN cuando el dominio de cada atributo es atómico: cada intersección de fila y columna guarda un solo valor del dominio, no un grupo repetido ni una lista.

`productos` y `lotes` cumplen esa condición.

- Cada columna almacena un valor escalar: un código, un nombre, una categoría, un precio, una cantidad o una fecha `AAAA-MM-DD`.
- No hay atributos multivaluados. El vínculo de un producto con sus lotes no se guarda como una lista dentro de `productos`; cada lote ocupa su propia fila en `lotes`.
- La clave primaria impide filas duplicadas: `sku` en `productos` y `lote_id` en `lotes`.

### Segunda forma normal (2FN)

Una relación está en 2FN cuando está en 1FN y todo atributo no primo depende funcionalmente de la clave candidata completa, no de un subconjunto propio de esa clave.

Ambas tablas cumplen 2FN porque su clave candidata es simple.

- En `productos`, `nombre`, `categoria` y `precio_regular` dependen de `sku` entero. No existe un subconjunto propio de la clave del que puedan depender.
- En `lotes`, `sku`, `cantidad_unidades`, `fecha_ingreso` y `fecha_caducidad` dependen de `lote_id` entero. `sku` es clave foránea, no forma parte de la clave primaria, así que no hay dependencia parcial de un lote respecto de solo una parte de su identificador.

### Tercera forma normal (3FN)

Una relación está en 3FN cuando está en 2FN y ningún atributo no primo depende transitivamente de la clave. Para toda dependencia no trivial `X → A`, `X` es superclave o `A` es atributo primo.

Ambas tablas cumplen 3FN.

- En `productos`, `categoria` no determina `nombre` ni `precio_regular`: muchos productos comparten `Perecible` o `No Perecible` con distinto nombre y precio. `precio_regular` tampoco determina el nombre ni la categoría. Los tres atributos no primos dependen de `sku` y no unos de otros.
- En `lotes`, ni la cantidad ni las fechas determinan el producto, y `sku` no determina la cantidad ni las fechas: un mismo producto tiene varios lotes. Cada atributo no primo depende de `lote_id` y no de otro atributo no primo.
- Los datos del producto (`nombre`, `categoria`, `precio_regular`) no se copian en `lotes`. Si `nombre` estuviera en `lotes`, existiría la dependencia transitiva `lote_id → sku → nombre`, con `sku` no primo y `nombre` no primo, y la tabla no estaría en 3FN. Esa dependencia queda entre relaciones: `lotes.sku` referencia `productos.sku`, y el nombre se obtiene por reunión, no por redundancia.
