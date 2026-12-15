/**
 * Pruebas de integración — logística Tiendas Mass
 *
 * Ejecutar desde la raíz del proyecto:
 *   npm run test:qa
 *
 * Framework: node:test (no hay Jest, Mocha ni Vitest en el proyecto).
 * La regla de negocio está en plan-de-pruebas.md.
 * MASS_QA_ESTRICTO=1 hace fallar la corrida si todavía se usan los mocks.
 */

'use strict';

const assert = require('node:assert/strict');
const { test } = require('node:test');
const fs = require('node:fs');
const path = require('node:path');

const FECHA_REFERENCIA = '2026-12-02';
const CATEGORIAS = ['lacteos', 'abarrotes', 'panaderia'];

const CATALOGO_EJEMPLO = [
  {
    sku: 'LAC-GL-400',
    nombre: 'Leche evaporada entera 400 g',
    categoria: 'lacteos',
    precio: 4.5,
    stock: 48,
    fechaElaboracion: '2026-10-01',
    fechaVencimiento: '2027-04-01',
  },
  {
    sku: 'LAC-YG-1L',
    nombre: 'Yogurt bebible fresa 1 L',
    categoria: 'lacteos',
    precio: 6.9,
    stock: 24,
    fechaElaboracion: '2026-11-20',
    fechaVencimiento: '2026-12-06',
  },
  {
    sku: 'LAC-QS-500',
    nombre: 'Queso fresco 500 g',
    categoria: 'lacteos',
    precio: 12.9,
    stock: 10,
    fechaElaboracion: '2026-11-25',
    fechaVencimiento: '2026-12-01',
  },
  {
    sku: 'ABA-AR-5K',
    nombre: 'Arroz extra 5 kg',
    categoria: 'abarrotes',
    precio: 18.9,
    stock: 30,
    fechaElaboracion: '2026-06-01',
    fechaVencimiento: '2027-06-01',
  },
  {
    sku: 'ABA-AC-1L',
    nombre: 'Aceite vegetal 1 L',
    categoria: 'abarrotes',
    precio: 9.5,
    stock: 0,
    fechaElaboracion: '2026-08-15',
    fechaVencimiento: '2027-02-15',
  },
  {
    sku: 'ABA-FI-500',
    nombre: 'Fideos spaghetti 500 g',
    categoria: 'abarrotes',
    precio: 3.2,
    stock: 80,
    fechaElaboracion: '2026-07-01',
    fechaVencimiento: '2026-12-05',
  },
  {
    sku: 'ABA-AZ-1K',
    nombre: 'Azúcar rubia 1 kg',
    categoria: 'abarrotes',
    precio: 4.1,
    stock: 15,
    fechaElaboracion: '2026-05-01',
    fechaVencimiento: '2026-12-02',
  },
  {
    sku: 'PAN-FR-UN',
    nombre: 'Pan francés unidad',
    categoria: 'panaderia',
    precio: 0.5,
    stock: 120,
    fechaElaboracion: '2026-12-02',
    fechaVencimiento: '2026-12-03',
  },
  {
    sku: 'PAN-CI-UN',
    nombre: 'Pan ciabatta',
    categoria: 'panaderia',
    precio: 3.5,
    stock: 40,
    fechaElaboracion: '2026-12-01',
    fechaVencimiento: '2026-12-09',
  },
  {
    sku: 'PAN-TV-POR',
    nombre: 'Torta de vainilla porción',
    categoria: 'panaderia',
    precio: 8,
    stock: 6,
    fechaElaboracion: '2026-11-28',
    fechaVencimiento: '2026-11-30',
  },
];

function porSku(sku) {
  const producto = CATALOGO_EJEMPLO.find((item) => item.sku === sku);
  if (!producto) {
    throw new Error(`SKU de ejemplo no encontrado: ${sku}`);
  }
  return producto;
}

function variante(skuBase, cambios) {
  return { ...porSku(skuBase), ...cambios };
}

class Pendiente extends Error {
  constructor(message) {
    super(message);
    this.name = 'Pendiente';
  }
}

function cargarModulo(relativo) {
  const absoluto = path.join(__dirname, relativo);
  if (!fs.existsSync(absoluto)) {
    return null;
  }
  return require(absoluto);
}

function conectar() {
  if (globalThis.MASS_LOGISTICA) {
    return globalThis.MASS_LOGISTICA;
  }

  const descuentos = cargarModulo('../src/descuentos.js');
  const catalogo = cargarModulo('../src/catalogo.js');
  const logistica = cargarModulo('../src/logistica.js');

  const calcularDescuento =
    (descuentos && descuentos.calcularDescuento) ||
    (logistica && logistica.calcularDescuento) ||
    null;

  const fuenteCatalogo = catalogo || (logistica && logistica.catalogo) || null;

  if (!calcularDescuento && !fuenteCatalogo) {
    return null;
  }

  return { calcularDescuento, catalogo: fuenteCatalogo };
}

const api = conectar();

function requiereCalculo() {
  if (!api || typeof api.calcularDescuento !== 'function') {
    throw new Pendiente(
      'Falta calcularDescuento. Exportarlo desde src/descuentos.js o asignar globalThis.MASS_LOGISTICA.'
    );
  }
}

function requiereCatalogo(metodo) {
  if (!api || !api.catalogo || typeof api.catalogo[metodo] !== 'function') {
    throw new Pendiente(
      `Falta catalogo.${metodo}. Exportarlo desde src/catalogo.js o asignar globalThis.MASS_LOGISTICA.`
    );
  }
}

function precioEsperable(producto) {
  if (typeof producto.precio !== 'number' || !Number.isFinite(producto.precio) || producto.precio <= 0) {
    return false;
  }
  const centimos = Math.round(producto.precio * 100);
  return Math.abs(producto.precio - centimos / 100) < 1e-9;
}

function afirmarCalculo(producto, esperado) {
  requiereCalculo();
  const resultado = api.calcularDescuento(producto, FECHA_REFERENCIA);
  assert.ok(resultado && typeof resultado === 'object', 'calcularDescuento debe devolver un objeto');
  for (const campo of Object.keys(esperado)) {
    const recibido = resultado[campo];
    const valorEsperado = esperado[campo];
    if (campo === 'motivos') {
      assert.deepStrictEqual(
        [...(recibido || [])].sort(),
        [...valorEsperado].sort(),
        `motivos: esperado ${JSON.stringify(valorEsperado)}, recibido ${JSON.stringify(recibido)}`
      );
      continue;
    }
    assert.deepStrictEqual(
      recibido,
      valorEsperado,
      `${campo}: esperado ${JSON.stringify(valorEsperado)}, recibido ${JSON.stringify(recibido)}`
    );
  }
  return resultado;
}

const resultados = [];

function caso(id, titulo, fn) {
  try {
    fn();
    resultados.push({ id, titulo, estado: 'ok' });
    console.log(`ok       ${id}  ${titulo}`);
  } catch (error) {
    if (error instanceof Pendiente) {
      resultados.push({ id, titulo, estado: 'pendiente', detalle: error.message });
      console.log(`pendiente ${id}  ${titulo}`);
      return;
    }
    resultados.push({ id, titulo, estado: 'fallo', detalle: error.message });
    console.log(`FALLO    ${id}  ${titulo}`);
    console.log(`         ${error.message}`);
  }
}

caso('DAT-01', 'El catálogo de ejemplo tiene un SKU por producto', () => {
  const skus = CATALOGO_EJEMPLO.map((item) => item.sku);
  assert.strictEqual(new Set(skus).size, skus.length);
  assert.strictEqual(CATALOGO_EJEMPLO.length, 10);
});

caso('DAT-02', 'Cada ejemplo usa una categoría de lácteos, abarrotes o panadería', () => {
  for (const producto of CATALOGO_EJEMPLO) {
    assert.ok(CATEGORIAS.includes(producto.categoria), producto.sku);
    assert.ok(producto.nombre.trim().length > 0, producto.sku);
    assert.ok(precioEsperable(producto), producto.sku);
    assert.ok(Number.isInteger(producto.stock) && producto.stock >= 0, producto.sku);
  }
});

caso('DAT-03', 'Hay al menos un producto de cada categoría', () => {
  for (const categoria of CATEGORIAS) {
    assert.ok(CATALOGO_EJEMPLO.some((item) => item.categoria === categoria), categoria);
  }
});

caso('VEN-01', 'Queso fresco vencido el día anterior queda bloqueado', () => {
  afirmarCalculo(porSku('LAC-QS-500'), {
    ok: true,
    bloqueado: true,
    disponible: false,
    porcentaje: 0,
    precioFinal: null,
    diasParaVencer: -1,
    estado: 'vencido',
    motivos: ['vencido'],
  });
});

caso('VEN-02', 'Arroz vencido por un día no recibe el descuento del día', () => {
  afirmarCalculo(variante('ABA-AR-5K', { sku: 'ABA-AR-VEN', fechaVencimiento: '2026-12-01' }), {
    ok: true,
    bloqueado: true,
    disponible: false,
    porcentaje: 0,
    precioFinal: null,
    diasParaVencer: -1,
    estado: 'vencido',
    motivos: ['vencido'],
  });
});

caso('VEN-03', 'Torta vencida sigue bloqueada aunque tenga stock', () => {
  afirmarCalculo(porSku('PAN-TV-POR'), {
    ok: true,
    bloqueado: true,
    disponible: false,
    porcentaje: 0,
    precioFinal: null,
    diasParaVencer: -2,
    estado: 'vencido',
    motivos: ['vencido'],
  });
});

caso('VEN-04', 'Queso vencido y agotado informa ambos motivos', () => {
  afirmarCalculo(variante('LAC-QS-500', { sku: 'LAC-QS-AGOT', stock: 0 }), {
    ok: true,
    bloqueado: true,
    disponible: false,
    porcentaje: 0,
    precioFinal: null,
    diasParaVencer: -1,
    estado: 'vencido',
    motivos: ['vencido', 'agotado'],
  });
});

caso('VEN-05', 'Leche con vencimiento antiguo queda bloqueada', () => {
  afirmarCalculo(variante('LAC-GL-400', { sku: 'LAC-GL-ANT', fechaVencimiento: '2025-01-01', stock: 4 }), {
    ok: true,
    bloqueado: true,
    disponible: false,
    porcentaje: 0,
    precioFinal: null,
    diasParaVencer: -700,
    estado: 'vencido',
    motivos: ['vencido'],
  });
});

caso('PRX-01', 'Pan ciabatta a 7 días recibe 20 %', () => {
  afirmarCalculo(porSku('PAN-CI-UN'), {
    ok: true,
    bloqueado: false,
    disponible: true,
    porcentaje: 20,
    precioFinal: 2.8,
    diasParaVencer: 7,
    estado: 'proximo',
    motivos: [],
  });
});

caso('PRX-02', 'Yogurt a 4 días recibe 20 %', () => {
  afirmarCalculo(porSku('LAC-YG-1L'), {
    ok: true,
    bloqueado: false,
    disponible: true,
    porcentaje: 20,
    precioFinal: 5.52,
    diasParaVencer: 4,
    estado: 'proximo',
    motivos: [],
  });
});

caso('PRX-03', 'Fideos a 3 días reciben 40 %', () => {
  afirmarCalculo(porSku('ABA-FI-500'), {
    ok: true,
    bloqueado: false,
    disponible: true,
    porcentaje: 40,
    precioFinal: 1.92,
    diasParaVencer: 3,
    estado: 'proximo',
    motivos: [],
  });
});

caso('PRX-04', 'Leche a 2 días recibe 40 %', () => {
  afirmarCalculo(variante('LAC-GL-400', { sku: 'LAC-GL-2D', fechaVencimiento: '2026-12-04' }), {
    ok: true,
    bloqueado: false,
    disponible: true,
    porcentaje: 40,
    precioFinal: 2.7,
    diasParaVencer: 2,
    estado: 'proximo',
    motivos: [],
  });
});

caso('PRX-05', 'Pan francés que vence mañana recibe 50 %', () => {
  afirmarCalculo(porSku('PAN-FR-UN'), {
    ok: true,
    bloqueado: false,
    disponible: true,
    porcentaje: 50,
    precioFinal: 0.25,
    diasParaVencer: 1,
    estado: 'proximo',
    motivos: [],
  });
});

caso('PRX-06', 'Azúcar que vence hoy recibe 60 % y sigue disponible', () => {
  afirmarCalculo(porSku('ABA-AZ-1K'), {
    ok: true,
    bloqueado: false,
    disponible: true,
    porcentaje: 60,
    precioFinal: 1.64,
    diasParaVencer: 0,
    estado: 'vence_hoy',
    motivos: [],
  });
});

caso('PRX-07', 'Leche a 8 días no lleva descuento', () => {
  afirmarCalculo(variante('LAC-GL-400', { sku: 'LAC-GL-8D', fechaVencimiento: '2026-12-10' }), {
    ok: true,
    bloqueado: false,
    disponible: true,
    porcentaje: 0,
    precioFinal: 4.5,
    diasParaVencer: 8,
    estado: 'vigente',
    motivos: [],
  });
});

caso('PRX-08', 'Leche evaporada de vigencia larga queda a precio de lista', () => {
  afirmarCalculo(porSku('LAC-GL-400'), {
    ok: true,
    bloqueado: false,
    disponible: true,
    porcentaje: 0,
    precioFinal: 4.5,
    estado: 'vigente',
    motivos: [],
  });
});

caso('PRX-09', 'El tramo de 4 días es 20 % en las tres categorías', () => {
  for (const categoria of CATEGORIAS) {
    afirmarCalculo(
      variante('LAC-YG-1L', {
        sku: `PRX-CAT-${categoria}`,
        nombre: `Producto de prueba ${categoria}`,
        categoria,
      }),
      {
        ok: true,
        porcentaje: 20,
        precioFinal: 5.52,
        diasParaVencer: 4,
        estado: 'proximo',
        disponible: true,
      }
    );
  }
});

caso('PRX-10', 'El precio final se redondea al céntimo', () => {
  afirmarCalculo(
    variante('ABA-AC-1L', {
      sku: 'ABA-RED',
      precio: 10.03,
      stock: 4,
      fechaVencimiento: '2026-12-06',
    }),
    {
      ok: true,
      porcentaje: 20,
      precioFinal: 8.02,
      diasParaVencer: 4,
      estado: 'proximo',
    }
  );
});

caso('PRX-11', 'Arroz con una unidad y 4 días para vencer sigue disponible al 20 %', () => {
  afirmarCalculo(
    variante('ABA-AR-5K', {
      sku: 'ABA-AR-1',
      stock: 1,
      fechaVencimiento: '2026-12-06',
    }),
    {
      ok: true,
      disponible: true,
      porcentaje: 20,
      precioFinal: 15.12,
      diasParaVencer: 4,
      estado: 'proximo',
      motivos: [],
    }
  );
});

caso('STK-01', 'Aceite vigente con stock cero no está disponible', () => {
  afirmarCalculo(porSku('ABA-AC-1L'), {
    ok: true,
    bloqueado: false,
    disponible: false,
    porcentaje: 0,
    precioFinal: 9.5,
    estado: 'vigente',
    motivos: ['agotado'],
  });
});

caso('STK-02', 'Fideos próximos a vencer y agotados calculan 40 % y no se ofrecen', () => {
  afirmarCalculo(variante('ABA-FI-500', { sku: 'ABA-FI-0', stock: 0 }), {
    ok: true,
    bloqueado: false,
    disponible: false,
    porcentaje: 40,
    precioFinal: 1.92,
    diasParaVencer: 3,
    estado: 'proximo',
    motivos: ['agotado'],
  });
});

caso('STK-03', 'Aceite con una unidad queda disponible', () => {
  afirmarCalculo(variante('ABA-AC-1L', { sku: 'ABA-AC-1', stock: 1 }), {
    ok: true,
    disponible: true,
    porcentaje: 0,
    precioFinal: 9.5,
    estado: 'vigente',
    motivos: [],
  });
});

caso('STK-04', 'Pan con stock negativo es un dato inválido', () => {
  afirmarCalculo(variante('PAN-FR-UN', { sku: 'PAN-STK-NEG', stock: -3 }), {
    ok: false,
    bloqueado: false,
    disponible: false,
    porcentaje: 0,
    precioFinal: null,
    estado: 'invalido',
    motivos: ['stock_invalido'],
  });
});

caso('STK-05', 'Azúcar que vence hoy y está agotada no sale a la venta', () => {
  afirmarCalculo(variante('ABA-AZ-1K', { sku: 'ABA-AZ-0', stock: 0 }), {
    ok: true,
    bloqueado: false,
    disponible: false,
    porcentaje: 60,
    precioFinal: 1.64,
    diasParaVencer: 0,
    estado: 'vence_hoy',
    motivos: ['agotado'],
  });
});

caso('PRE-01', 'Precio de −0.01 se rechaza', () => {
  afirmarCalculo(variante('LAC-GL-400', { sku: 'LAC-PRE-001', precio: -0.01 }), {
    ok: false,
    disponible: false,
    porcentaje: 0,
    precioFinal: null,
    estado: 'invalido',
    motivos: ['precio_invalido'],
  });
});

caso('PRE-02', 'Yogurt con precio negativo no entra al tramo de descuento', () => {
  afirmarCalculo(variante('LAC-YG-1L', { sku: 'LAC-YG-NEG', precio: -6.9 }), {
    ok: false,
    disponible: false,
    porcentaje: 0,
    precioFinal: null,
    estado: 'invalido',
    motivos: ['precio_invalido'],
  });
});

caso('PRE-03', 'Precio cero se rechaza', () => {
  afirmarCalculo(variante('ABA-AR-5K', { sku: 'ABA-PRE-0', precio: 0 }), {
    ok: false,
    disponible: false,
    porcentaje: 0,
    precioFinal: null,
    estado: 'invalido',
    motivos: ['precio_invalido'],
  });
});

caso('PRE-04', 'Precio de 0.10 que vence mañana recibe 50 %', () => {
  afirmarCalculo(variante('PAN-FR-UN', { sku: 'PAN-MIN', precio: 0.1, stock: 8 }), {
    ok: true,
    disponible: true,
    porcentaje: 50,
    precioFinal: 0.05,
    diasParaVencer: 1,
    estado: 'proximo',
  });
});

caso('PRE-05', 'Precio con tres decimales se rechaza', () => {
  afirmarCalculo(variante('ABA-AC-1L', { sku: 'ABA-DEC', precio: 9.505, stock: 4 }), {
    ok: false,
    disponible: false,
    porcentaje: 0,
    precioFinal: null,
    estado: 'invalido',
    motivos: ['precio_invalido'],
  });
});

caso('PRE-06', 'Precio enviado como texto se rechaza', () => {
  afirmarCalculo(variante('ABA-FI-500', { sku: 'ABA-TXT', precio: '3.20', fechaVencimiento: '2027-06-01' }), {
    ok: false,
    disponible: false,
    porcentaje: 0,
    precioFinal: null,
    estado: 'invalido',
    motivos: ['precio_invalido'],
  });
});

caso('FEC-01', 'Vencimiento nulo no produce descuento', () => {
  afirmarCalculo(variante('LAC-GL-400', { sku: 'LAC-FEC-N', fechaVencimiento: null }), {
    ok: false,
    disponible: false,
    porcentaje: 0,
    precioFinal: null,
    diasParaVencer: null,
    estado: 'invalido',
    motivos: ['fecha_invalida'],
  });
});

caso('FEC-02', 'Vencimiento vacío no produce descuento', () => {
  afirmarCalculo(variante('ABA-AC-1L', { sku: 'ABA-FEC-V', fechaVencimiento: '', stock: 2 }), {
    ok: false,
    disponible: false,
    porcentaje: 0,
    precioFinal: null,
    diasParaVencer: null,
    estado: 'invalido',
    motivos: ['fecha_invalida'],
  });
});

caso('FEC-03', 'La fecha 2026-02-31 es inválida', () => {
  afirmarCalculo(variante('LAC-YG-1L', { sku: 'LAC-FEC-31', fechaVencimiento: '2026-02-31' }), {
    ok: false,
    disponible: false,
    porcentaje: 0,
    precioFinal: null,
    diasParaVencer: null,
    estado: 'invalido',
    motivos: ['fecha_invalida'],
  });
});

caso('FEC-04', 'La fecha 2026-13-01 es inválida', () => {
  afirmarCalculo(variante('ABA-AR-5K', { sku: 'ABA-FEC-13', fechaVencimiento: '2026-13-01' }), {
    ok: false,
    disponible: false,
    porcentaje: 0,
    precioFinal: null,
    estado: 'invalido',
    motivos: ['fecha_invalida'],
  });
});

caso('FEC-05', 'Una fecha DD/MM/AAAA no cumple el contrato ISO', () => {
  afirmarCalculo(variante('ABA-FI-500', { sku: 'ABA-FEC-FMT', fechaVencimiento: '02/12/2026' }), {
    ok: false,
    disponible: false,
    porcentaje: 0,
    precioFinal: null,
    estado: 'invalido',
    motivos: ['fecha_invalida'],
  });
});

caso('FEC-06', 'Elaboración posterior al vencimiento es incoherente', () => {
  afirmarCalculo(
    variante('LAC-QS-500', {
      sku: 'LAC-FEC-ORD',
      fechaElaboracion: '2026-12-10',
      fechaVencimiento: '2026-12-01',
    }),
    {
      ok: false,
      disponible: false,
      porcentaje: 0,
      precioFinal: null,
      estado: 'invalido',
      motivos: ['fecha_incoherente'],
    }
  );
});

caso('FEC-07', 'Elaboración en el futuro es incoherente', () => {
  afirmarCalculo(
    variante('PAN-FR-UN', {
      sku: 'PAN-FEC-FUT',
      fechaElaboracion: '2026-12-20',
      fechaVencimiento: '2026-12-22',
    }),
    {
      ok: false,
      disponible: false,
      porcentaje: 0,
      precioFinal: null,
      estado: 'invalido',
      motivos: ['fecha_incoherente'],
    }
  );
});

caso('FEC-08', 'Una fecha con hora no cumple el contrato', () => {
  afirmarCalculo(variante('ABA-AZ-1K', { sku: 'ABA-FEC-HORA', fechaVencimiento: '2026-12-02T23:59:00' }), {
    ok: false,
    disponible: false,
    porcentaje: 0,
    precioFinal: null,
    estado: 'invalido',
    motivos: ['fecha_invalida'],
  });
});

caso('CAT-01', 'El catálogo acepta un producto válido de cada categoría', () => {
  requiereCatalogo('validar');
  for (const sku of ['LAC-GL-400', 'ABA-AR-5K', 'PAN-FR-UN']) {
    const validacion = api.catalogo.validar(porSku(sku));
    assert.strictEqual(validacion.ok, true, sku);
    assert.deepStrictEqual(validacion.errores, [], sku);
  }
});

caso('CAT-02', 'Un SKU duplicado no vuelve a entrar', () => {
  requiereCatalogo('validar');
  requiereCatalogo('registrar');
  const producto = variante('ABA-AR-5K', {});
  const primera = api.catalogo.registrar(producto);
  assert.strictEqual(primera.ok, true);
  const segunda = api.catalogo.registrar({ ...producto });
  assert.strictEqual(segunda.ok, false);
  assert.ok(segunda.errores.includes('sku_duplicado'));
});

caso('CAT-03', 'Un SKU inexistente no devuelve producto', () => {
  requiereCatalogo('buscar');
  const busqueda = api.catalogo.buscar('SKU-NO-EXISTE');
  assert.strictEqual(busqueda.ok, false);
  assert.ok(busqueda.errores.includes('sku_inexistente'));
  assert.strictEqual(busqueda.producto, null);
});

caso('CAT-04', 'Una categoría fuera de lácteos, abarrotes y panadería se rechaza', () => {
  requiereCatalogo('validar');
  const validacion = api.catalogo.validar(
    variante('ABA-AR-5K', {
      sku: 'BEB-001',
      nombre: 'Gaseosa cola 500 ml',
      categoria: 'bebidas',
      precio: 3.5,
      stock: 10,
    })
  );
  assert.strictEqual(validacion.ok, false);
  assert.ok(validacion.errores.includes('categoria_invalida'));
});

caso('CAT-05', 'Falta el SKU en el alta', () => {
  requiereCatalogo('validar');
  const validacion = api.catalogo.validar(variante('PAN-FR-UN', { sku: '' }));
  assert.strictEqual(validacion.ok, false);
  assert.ok(validacion.errores.includes('sku_obligatorio'));
});

caso('CAT-06', 'La consulta de vendibles excluye vencidos y stock en cero', () => {
  requiereCatalogo('consultarVendibles');
  const vendibles = api.catalogo.consultarVendibles(FECHA_REFERENCIA, CATALOGO_EJEMPLO);
  const skus = vendibles.map((item) => item.sku).sort();
  assert.deepStrictEqual(skus, [
    'ABA-AR-5K',
    'ABA-AZ-1K',
    'ABA-FI-500',
    'LAC-GL-400',
    'LAC-YG-1L',
    'PAN-CI-UN',
    'PAN-FR-UN',
  ]);
});

caso('INT-01', 'El yogurt aceptado por el catálogo sale a 5.52', () => {
  requiereCatalogo('validar');
  const producto = porSku('LAC-YG-1L');
  const validacion = api.catalogo.validar(producto);
  assert.strictEqual(validacion.ok, true);
  afirmarCalculo(producto, {
    porcentaje: 20,
    precioFinal: 5.52,
    disponible: true,
    estado: 'proximo',
  });
});

caso('INT-02', 'Los vencidos no aparecen entre los vendibles', () => {
  requiereCatalogo('consultarVendibles');
  const lote = [porSku('PAN-TV-POR'), porSku('LAC-QS-500'), porSku('LAC-GL-400')];
  const vendibles = api.catalogo.consultarVendibles(FECHA_REFERENCIA, lote);
  assert.deepStrictEqual(
    vendibles.map((item) => item.sku),
    ['LAC-GL-400']
  );
});

caso('INT-03', 'Un queso con precio negativo no queda consultable', () => {
  requiereCatalogo('validar');
  requiereCatalogo('registrar');
  requiereCatalogo('buscar');
  const producto = variante('LAC-QS-500', { sku: 'LAC-QS-NEG', precio: -12.9 });
  const validacion = api.catalogo.validar(producto);
  assert.strictEqual(validacion.ok, false);
  assert.ok(validacion.errores.includes('precio_invalido'));
  const alta = api.catalogo.registrar(producto);
  assert.strictEqual(alta.ok, false);
  const busqueda = api.catalogo.buscar('LAC-QS-NEG');
  assert.strictEqual(busqueda.ok, false);
});

caso('INT-04', 'El yogurt con fecha 2026-02-31 no recibe descuento', () => {
  const producto = variante('LAC-YG-1L', { sku: 'LAC-YG-MAL', fechaVencimiento: '2026-02-31' });
  requiereCatalogo('validar');
  const validacion = api.catalogo.validar(producto);
  assert.strictEqual(validacion.ok, false);
  assert.ok(validacion.errores.includes('fecha_invalida'));
  afirmarCalculo(producto, {
    ok: false,
    porcentaje: 0,
    precioFinal: null,
    estado: 'invalido',
    motivos: ['fecha_invalida'],
  });
});

function resumir() {
  const conteo = { ok: 0, pendiente: 0, fallo: 0 };
  for (const item of resultados) {
    conteo[item.estado] += 1;
  }

  console.log('');
  console.log(
    `Resumen: ${conteo.ok} ok, ${conteo.pendiente} pendientes, ${conteo.fallo} fallos. Fecha de referencia ${FECHA_REFERENCIA}.`
  );

  if (!api) {
    console.log(
      'Integración pendiente: aún no están src/descuentos.js ni src/catalogo.js. Los casos de cálculo y catálogo esperan esa conexión.'
    );
  }

  const estricto = process.env.MASS_QA_ESTRICTO === '1';
  if (conteo.fallo > 0 || (estricto && conteo.pendiente > 0)) {
    process.exitCode = 1;
  }
}

resumir();
