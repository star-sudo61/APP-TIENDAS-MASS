/**
 * Casos límite — errores críticos de logística Tiendas Mass
 *
 * Ejecutar desde la raíz del proyecto:
 *   npm run test:qa
 *
 * Framework: node:test (no hay Jest, Mocha ni Vitest en el proyecto).
 * Cubre vencimiento en 0 días, días negativos, stock en cero, precio 0 o
 * negativo y fechas que no cumplen AAAA-MM-DD.
 * MASS_QA_ESTRICTO=1 hace fallar la corrida si todavía se usan los mocks.
 */

'use strict';

const assert = require('node:assert/strict');
const { test } = require('node:test');
const fs = require('node:fs');
const path = require('node:path');

const FECHA_REFERENCIA = '2026-12-02';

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
    console.log(`ok        ${id}  ${titulo}`);
  } catch (error) {
    if (error instanceof Pendiente) {
      resultados.push({ id, titulo, estado: 'pendiente', detalle: error.message });
      console.log(`pendiente ${id}  ${titulo}`);
      return;
    }
    resultados.push({ id, titulo, estado: 'fallo', detalle: error.message });
    console.log(`FALLO     ${id}  ${titulo}`);
    console.log(`          ${error.message}`);
  }
}

caso('LIM-HOY-01', 'Azúcar que vence hoy se vende con 60 % y no se bloquea', () => {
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

caso('LIM-HOY-02', 'Leche que vence el día de referencia recibe 60 %', () => {
  afirmarCalculo(variante('LAC-GL-400', { sku: 'LAC-GL-HOY', fechaVencimiento: '2026-12-02' }), {
    ok: true,
    bloqueado: false,
    disponible: true,
    porcentaje: 60,
    precioFinal: 1.8,
    diasParaVencer: 0,
    estado: 'vence_hoy',
    motivos: [],
  });
});

caso('LIM-HOY-03', 'Pan francés que vence hoy recibe 60 %', () => {
  afirmarCalculo(variante('PAN-FR-UN', { sku: 'PAN-FR-HOY', fechaVencimiento: '2026-12-02' }), {
    ok: true,
    bloqueado: false,
    disponible: true,
    porcentaje: 60,
    precioFinal: 0.2,
    diasParaVencer: 0,
    estado: 'vence_hoy',
    motivos: [],
  });
});

caso('LIM-HOY-04', 'Azúcar que vence hoy y está agotada no sale a la venta', () => {
  afirmarCalculo(variante('ABA-AZ-1K', { sku: 'ABA-AZ-HOY-0', stock: 0 }), {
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

caso('LIM-VEN-01', 'Queso vencido por un día queda bloqueado para la venta', () => {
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

caso('LIM-VEN-02', 'Torta vencida por dos días queda bloqueada', () => {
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

caso('LIM-VEN-03', 'Leche con vencimiento muy anterior queda bloqueada', () => {
  afirmarCalculo(
    variante('LAC-GL-400', { sku: 'LAC-GL-ANT', fechaVencimiento: '2025-01-01', stock: 4 }),
    {
      ok: true,
      bloqueado: true,
      disponible: false,
      porcentaje: 0,
      precioFinal: null,
      diasParaVencer: -700,
      estado: 'vencido',
      motivos: ['vencido'],
    }
  );
});

caso('LIM-VEN-04', 'Queso vencido y con stock cero sigue bloqueado', () => {
  afirmarCalculo(variante('LAC-QS-500', { sku: 'LAC-QS-0', stock: 0 }), {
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

caso('LIM-VEN-05', 'Los productos con días negativos no entran a vendibles', () => {
  requiereCatalogo('consultarVendibles');
  const lote = [porSku('LAC-QS-500'), porSku('PAN-TV-POR'), porSku('LAC-GL-400')];
  const vendibles = api.catalogo.consultarVendibles(FECHA_REFERENCIA, lote);
  assert.deepStrictEqual(
    vendibles.map((item) => item.sku),
    ['LAC-GL-400']
  );
});

caso('LIM-STK-01', 'Aceite vigente con stock cero no está disponible', () => {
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

caso('LIM-STK-02', 'Fideos próximos a vencer con stock cero no se ofrecen', () => {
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

caso('LIM-STK-03', 'Aceite con una unidad cruza el límite y queda disponible', () => {
  afirmarCalculo(variante('ABA-AC-1L', { sku: 'ABA-AC-1', stock: 1 }), {
    ok: true,
    bloqueado: false,
    disponible: true,
    porcentaje: 0,
    precioFinal: 9.5,
    estado: 'vigente',
    motivos: [],
  });
});

caso('LIM-PRE-01', 'Arroz con precio 0 se rechaza', () => {
  afirmarCalculo(variante('ABA-AR-5K', { sku: 'ABA-PRE-0', precio: 0 }), {
    ok: false,
    bloqueado: false,
    disponible: false,
    porcentaje: 0,
    precioFinal: null,
    estado: 'invalido',
    motivos: ['precio_invalido'],
  });
});

caso('LIM-PRE-02', 'Leche con precio −0.01 se rechaza', () => {
  afirmarCalculo(variante('LAC-GL-400', { sku: 'LAC-PRE-001', precio: -0.01 }), {
    ok: false,
    bloqueado: false,
    disponible: false,
    porcentaje: 0,
    precioFinal: null,
    estado: 'invalido',
    motivos: ['precio_invalido'],
  });
});

caso('LIM-PRE-03', 'Yogurt con precio negativo no entra al descuento por vencimiento', () => {
  afirmarCalculo(variante('LAC-YG-1L', { sku: 'LAC-YG-NEG', precio: -6.9 }), {
    ok: false,
    bloqueado: false,
    disponible: false,
    porcentaje: 0,
    precioFinal: null,
    estado: 'invalido',
    motivos: ['precio_invalido'],
  });
});

caso('LIM-PRE-04', 'Un queso con precio negativo no queda guardado en el catálogo', () => {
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
  assert.strictEqual(busqueda.producto, null);
});

caso('LIM-FEC-01', 'Vencimiento nulo es formato inválido', () => {
  afirmarCalculo(variante('LAC-GL-400', { sku: 'LAC-FEC-N', fechaVencimiento: null }), {
    ok: false,
    bloqueado: false,
    disponible: false,
    porcentaje: 0,
    precioFinal: null,
    diasParaVencer: null,
    estado: 'invalido',
    motivos: ['fecha_invalida'],
  });
});

caso('LIM-FEC-02', 'Vencimiento vacío es formato inválido', () => {
  afirmarCalculo(variante('ABA-AC-1L', { sku: 'ABA-FEC-V', fechaVencimiento: '', stock: 2 }), {
    ok: false,
    bloqueado: false,
    disponible: false,
    porcentaje: 0,
    precioFinal: null,
    diasParaVencer: null,
    estado: 'invalido',
    motivos: ['fecha_invalida'],
  });
});

caso('LIM-FEC-03', 'La fecha 2026-02-31 no se corrige a marzo', () => {
  afirmarCalculo(variante('LAC-YG-1L', { sku: 'LAC-FEC-31', fechaVencimiento: '2026-02-31' }), {
    ok: false,
    bloqueado: false,
    disponible: false,
    porcentaje: 0,
    precioFinal: null,
    diasParaVencer: null,
    estado: 'invalido',
    motivos: ['fecha_invalida'],
  });
});

caso('LIM-FEC-04', 'La fecha 2026-13-01 es inválida', () => {
  afirmarCalculo(variante('ABA-AR-5K', { sku: 'ABA-FEC-13', fechaVencimiento: '2026-13-01' }), {
    ok: false,
    bloqueado: false,
    disponible: false,
    porcentaje: 0,
    precioFinal: null,
    diasParaVencer: null,
    estado: 'invalido',
    motivos: ['fecha_invalida'],
  });
});

caso('LIM-FEC-05', 'El formato DD/MM/AAAA se rechaza', () => {
  afirmarCalculo(variante('ABA-FI-500', { sku: 'ABA-FEC-FMT', fechaVencimiento: '02/12/2026' }), {
    ok: false,
    bloqueado: false,
    disponible: false,
    porcentaje: 0,
    precioFinal: null,
    diasParaVencer: null,
    estado: 'invalido',
    motivos: ['fecha_invalida'],
  });
});

caso('LIM-FEC-06', 'Una fecha con hora se rechaza', () => {
  afirmarCalculo(
    variante('ABA-AZ-1K', { sku: 'ABA-FEC-HORA', fechaVencimiento: '2026-12-02T23:59:00' }),
    {
      ok: false,
      bloqueado: false,
      disponible: false,
      porcentaje: 0,
      precioFinal: null,
      diasParaVencer: null,
      estado: 'invalido',
      motivos: ['fecha_invalida'],
    }
  );
});

caso('LIM-FEC-07', 'El formato DD-MM-AAAA se rechaza', () => {
  afirmarCalculo(variante('PAN-FR-UN', { sku: 'PAN-FEC-DMY', fechaVencimiento: '02-12-2026' }), {
    ok: false,
    bloqueado: false,
    disponible: false,
    porcentaje: 0,
    precioFinal: null,
    diasParaVencer: null,
    estado: 'invalido',
    motivos: ['fecha_invalida'],
  });
});

caso('LIM-FEC-08', 'El día sin cero a la izquierda se rechaza', () => {
  afirmarCalculo(variante('ABA-AR-5K', { sku: 'ABA-FEC-PAD', fechaVencimiento: '2026-12-2' }), {
    ok: false,
    bloqueado: false,
    disponible: false,
    porcentaje: 0,
    precioFinal: null,
    diasParaVencer: null,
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
    `Resumen casos límite: ${conteo.ok} ok, ${conteo.pendiente} pendientes, ${conteo.fallo} fallos. Fecha de referencia ${FECHA_REFERENCIA}.`
  );

  if (!api) {
    console.log(
      'Integración pendiente: aún no están src/descuentos.js ni src/catalogo.js. Actualizar reporte-qa.md cuando cada caso pase a ok.'
    );
  }

  const estricto = process.env.MASS_QA_ESTRICTO === '1';
  if (conteo.fallo > 0 || (estricto && conteo.pendiente > 0)) {
    process.exitCode = 1;
  }
}

resumir();
