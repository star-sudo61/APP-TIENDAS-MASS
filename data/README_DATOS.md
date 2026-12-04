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
