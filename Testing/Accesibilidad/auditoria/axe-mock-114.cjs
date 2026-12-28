#!/usr/bin/env node
/**
 * Auditoría axe-core con datos simulados (issue #114, ACC-05).
 *
 * No necesita backend ni cuentas: levanta `next dev --webpack` del frontend indicado,
 * inyecta una sesión falsa en localStorage, responde la API con datos de prueba
 * (Playwright `route`), corre axe-core con las etiquetas WCAG 2.2 AA en 1280x720 y
 * 390x844 y mide el ancho de la página con el texto al 200 %. Al terminar apaga el
 * servidor. No envía formularios ni modifica datos.
 *
 * Uso (desde la raíz del repositorio):
 *   node Testing/Accesibilidad/auditoria/axe-mock-114.cjs auditar \
 *     --app Frontend/al_lado-app --out /tmp/despues.json [--port 3123] [--rutas regex]
 *   node Testing/Accesibilidad/auditoria/axe-mock-114.cjs comparar \
 *     --antes /tmp/antes.json --despues /tmp/despues.json --out resumen.json \
 *     [--base-ref db09289] [--head-ref <sha>]
 *
 * Requiere las dependencias del frontend instaladas (@playwright/test,
 * @axe-core/playwright, next). Si el Chromium de Playwright instalado no coincide con
 * la versión esperada, indicar el ejecutable con CHROMIUM_PATH.
 */
const path = require('path');
const fs = require('fs');
const { spawn } = require('child_process');

const REPO = path.resolve(__dirname, '../../..');
const DEFAULT_APP = path.join(REPO, 'Frontend/al_lado-app');

function args(argv) {
  const out = { _: [] };
  for (let i = 0; i < argv.length; i++) {
    if (argv[i].startsWith('--')) out[argv[i].slice(2)] = argv[++i];
    else out._.push(argv[i]);
  }
  return out;
}

// --- Rutas auditadas -------------------------------------------------------
const ADMIN = ['comunicados', 'comunicados/nuevo', 'dashboard', 'donaciones', 'empresas', 'etiquetas', 'foro',
  'oportunidades', 'personas', 'personas/administradores/nuevo', 'publicaciones', 'publicidad', 'publicidad/nueva',
  'reportes', 'suscripciones', 'usuarios'].map((r) => ['admin', '/admin/' + r]);
const EMPLEADOR = ['anuncios', 'anuncios/nuevo', 'candidatos', 'contratos', 'dashboard', 'empresa', 'favoritos',
  'notificaciones', 'perfil', 'plan', 'seguridad', 'solicitudes', 'solicitudes/nueva', 'trabajadores',
  'transferencias', 'valoraciones'].map((r) => ['empleador', '/empleador/' + r]);
const TRABAJADOR = [['trabajador', '/trabajador/perfil'], ['trabajador', '/trabajador/notificaciones']];
const RUTAS = [...ADMIN, ...EMPLEADOR, ...TRABAJADOR];

const VIEWPORTS = { escritorio: { width: 1280, height: 720 }, movil: { width: 390, height: 844 } };
const TAGS = ['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa'];

// --- Datos simulados de la API ---------------------------------------------
const u = (id, nombre) => ({ id, nombre, email: nombre.toLowerCase().replace(/\s+/g, '.') + '@mail.com' });
const SESIONES = { admin: u(1, 'Ada Admin'), empleador: u(7, 'Emilia Empleadora'), trabajador: u(9, 'Tomas Trabajador') };
const D = '2026-11-01T10:00:00';
const opRes = (id) => ({ id, titulo: 'Pintura de living ' + id, contenido: 'Pintar 20 m2', ubicacion: 'Córdoba',
  modalidad: 'PRESENCIAL', rangoSalarial: '100000-200000', activa: true, fechaCreacion: D });
const op = (id) => ({ ...opRes(id), autor: SESIONES.empleador, destacada: false, etiquetas: [{ id: 1, nombre: 'Pintura' }], postulaciones: [] });
const post = (id, estado) => ({ id, titulo: 'Postulación ' + id, contenido: 'Tengo experiencia', fechaCreacion: D,
  autor: u(20 + id, 'Juan Perez ' + id), estado, remuneracionPretendida: 150000, oportunidadLaboral: opRes(1) });
const pag = (content) => ({ content, page: 0, totalPages: 2, totalElements: content.length + 10 });
const trab = (id) => ({ id, nombre: 'Juan Perez ' + id, email: `juan${id}@mail.com`, telefono: '3510000000', habilitado: true,
  type: 'trabajador', sector: 'Construcción', biografia: 'Pintor con 10 años', especialidades: [{ id: 1, nombre: 'Pintura' }],
  portafolioItems: [], horarios: [] });
const comunicado = (id) => ({ id, titulo: 'Comunicado ' + id, contenido: 'Mantenimiento programado', alcance: 'TODOS', fechaEmision: D, emisor: SESIONES.admin });
const foro = (id) => ({ id, titulo: 'Consulta ' + id, contenido: 'Texto de la publicación', categoria: 'GENERAL', fechaCreacion: D, autor: u(21, 'Juan Perez') });
const publi = (id) => ({ id, titulo: 'Anuncio ' + id, contenido: 'Promo', urlImagen: '', urlDestino: 'https://example.com',
  fechaInicio: '2026-10-01', fechaFin: '2026-12-31', activa: true, anunciante: SESIONES.empleador });
const reporte = (id, estado) => ({ id, motivo: 'SPAM', descripcion: 'Contenido repetido', estado, fechaCreacion: D,
  reportante: u(21, 'Juan Perez'), reportado: u(22, 'Pedro Gomez') });
const susc = (id) => ({ id, usuario: SESIONES.empleador, nivel: 'PRO', fechaInicio: '2026-10-01', fechaFin: '2026-12-01', activa: true, vigente: true });
const don = (id, estado) => ({ id, monto: 5000, moneda: 'ARS', mecanismoPago: 'TRANSFERENCIA', estado, fechaDonacion: D,
  usuario: SESIONES.empleador, banco: 'Banco Nación', tipoTransferencia: 'CBU', asuntoTransferencia: 'Aporte' });
const valor = (id) => ({ id, puntuacion: 4, comentario: 'Muy prolijo', fechaCreacion: D, autor: SESIONES.empleador, trabajador: u(21, 'Juan Perez') });
const empresa = (id, verif) => ({ id, empleador: u(id, 'Empresa Titular ' + id),
  perfil: { id: 100 + id, nombreEmpresa: 'Construcciones ' + id, cuit: '20-12345678-9', verificado: verif, descripcion: 'Obras' } });
const notif = (id, leida) => ({ id, titulo: 'Nueva postulación', mensaje: 'Juan se postuló', tipo: 'POSTULACION_RECIBIDA',
  referenciaId: 1, leida, fechaCreacion: D });
const contrato = (id, estado) => ({ id, estado, remuneracionPretendida: 150000, fechaCreacion: D, trabajador: u(21, 'Juan Perez'),
  empleador: SESIONES.empleador, oportunidad: opRes(1) });
const metricas = { totalIngresos: '$ 120.000', metricContratos: 12, metricTrabajadores: 40, metricAvg: '4.3', dineroComunidad: '$ 30.000',
  trabajosCompletados: 8, tendencias: [{ nombre: 'Pintura', cantidad: 5, porcentaje: 50, colorClass: 'bg-amber-400' },
    { nombre: 'Plomería', cantidad: 3, porcentaje: 30, colorClass: 'bg-sky-400' }],
  usuariosActivos: 30, usuariosInactivos: 3, postulacionesPorEstado: { PENDIENTE: 3, SELECCIONADA: 2, COMPLETADA: 1 } };
const empleadorDTO = { ...SESIONES.empleador, telefono: '3510000000', habilitado: true,
  perfilEmpresarial: { id: 107, nombreEmpresa: 'Construcciones Emilia', cuit: '20-12345678-9', descripcion: 'Obras', verificado: true },
  oportunidades: [opRes(1), opRes(2)] };
const estadisticas = { id: 9, nombre: SESIONES.trabajador.nombre, email: SESIONES.trabajador.email, ingresosTotales: 1000,
  ingresosUltimos3Meses: 500, ingresosDisponibles: true, valoracionesCount: 2, promedioValoraciones: 4, ofertasPublicadas: 0,
  postulacionesEnviadas: 3, postulacionesSeleccionadas: 1, postulacionesCompletadas: 1, nivelRecomendacion: 4,
  perfilCompleto: true, ultimoLogin: D, suscripcionActiva: false };

const API_RESPUESTAS = [
  [/^\/api\/admin\/dashboard\/metrics$/, () => metricas],
  [/^\/api\/admin\/publicidades$/, () => pag([publi(1), publi(2)])],
  [/^\/api\/admin\/empresas$/, () => pag([empresa(7, true), empresa(8, false)])],
  [/^\/api\/admin\/donaciones$/, () => pag([don(1, 'PENDIENTE'), don(2, 'VERIFICADO')])],
  [/^\/api\/admin\/suscripciones$/, () => pag([susc(1), { ...susc(2), activa: false, vigente: false }])],
  [/^\/api\/admin\/reportes$/, () => pag([reporte(1, 'PENDIENTE'), reporte(2, 'RESUELTO')])],
  [/^\/api\/admin\/foro$/, () => pag([foro(1), foro(2)])],
  [/^\/api\/admin\/valoraciones$/, () => pag([valor(1)])],
  [/^\/api\/admin\/comunicados$/, () => pag([comunicado(1), comunicado(2)])],
  [/^\/api\/admin\/oportunidades\/\d+\/postulaciones$/, () => pag([post(1, 'PENDIENTE')])],
  [/^\/api\/admin\/oportunidades$/, () => pag([op(1), op(2)])],
  [/^\/usuarios$/, () => [{ ...trab(21), suscripcionActiva: true }, { ...SESIONES.empleador, type: 'empleador', habilitado: false }]],
  [/^\/administradores$/, () => [{ ...SESIONES.admin, nivelAcceso: 'TOTAL', habilitado: true }]],
  [/^\/etiquetas$/, () => [{ id: 1, nombre: 'Pintura' }, { id: 2, nombre: 'Plomería' }]],
  [/^\/oportunidades$/, () => [op(1), op(2)]],
  [/^\/oportunidades\/\d+$/, () => op(1)],
  [/^\/postulaciones$/, () => [post(1, 'PENDIENTE'), post(2, 'SELECCIONADA'), post(3, 'COMPLETADA')]],
  [/^\/contratos\/historial\/(empleador|trabajador\/\d+)$/, () => [contrato(1, 'SELECCIONADA'), contrato(2, 'COMPLETADA')]],
  [/^\/favoritos\/empleador\/\d+$/, () => [{ id: 1, empleador: SESIONES.empleador, trabajador: u(21, 'Juan Perez'), fechaGuardado: D }]],
  [/^\/notificaciones\/usuario\/\d+\/no-leidas$/, () => ({ noLeidas: 1 })],
  [/^\/notificaciones\/usuario\/\d+$/, () => [notif(1, false), notif(2, true)]],
  [/^\/empleadores\/\d+$/, () => empleadorDTO],
  [/^\/empleadores$/, () => [empleadorDTO]],
  [/^\/trabajadores(\/filtrar)?$/, () => [trab(21), trab(22)]],
  [/^\/trabajadores\/(\d+|por-email)\/estadisticas$/, () => estadisticas],
  [/^\/trabajadores\/\d+$/, () => ({ ...trab(9), nombre: SESIONES.trabajador.nombre, email: SESIONES.trabajador.email })],
  [/^\/suscripciones\/usuario\/\d+$/, () => susc(1)],
  [/^\/suscripciones$/, () => [susc(1)]],
  [/^\/donaciones(\/usuario\/\d+)?$/, () => [don(1, 'PENDIENTE'), don(2, 'VERIFICADO')]],
  [/^\/valoraciones\/trabajador\/\d+\/promedio$/, () => 4.2],
  [/^\/valoraciones\/(autor|trabajador)\/\d+$/, () => [valor(1), valor(2)]],
  [/^\/publicidades(\/anunciante\/\d+|\/vigentes)?$/, () => [publi(1), publi(2)]],
  [/^\/comunicados(\/alcance\/.+)?$/, () => [comunicado(1)]],
  [/^\/foro(\/autor\/\d+)?$/, () => [foro(1), foro(2)]],
  [/^\/reportes(\/estado\/.+)?$/, () => [reporte(1, 'PENDIENTE')]],
  [/^\/preferencias\/trabajador\/\d+$/, () => ({ id: 1, notificarEmail: true, notificarPush: false })],
  [/^\/auth\/me$/, () => ({ id: 1 })],
];

function respuesta(method, ruta) {
  if (method !== 'GET') return {};
  const hit = API_RESPUESTAS.find(([re]) => re.test(ruta));
  return hit ? hit[1]() : [];
}

function tokenFalso(uid, roles, email) {
  const b = (o) => Buffer.from(JSON.stringify(o)).toString('base64url');
  return `${b({ alg: 'none' })}.${b({ uid, sub: email, roles })}.firma`;
}

// --- Servidor ---------------------------------------------------------------
async function levantarServidor(app, port, apiUrl) {
  const bin = path.join(app, 'node_modules/.bin/next');
  const log = [];
  const child = spawn(bin, ['dev', '--webpack', '--hostname', '127.0.0.1', '--port', String(port)], {
    cwd: app, detached: true, env: { ...process.env, NEXT_PUBLIC_API_URL: apiUrl, NEXT_TELEMETRY_DISABLED: '1' },
  });
  child.stdout.on('data', (d) => log.push(String(d)));
  child.stderr.on('data', (d) => log.push(String(d)));
  const apagar = () => { try { process.kill(-child.pid, 'SIGTERM'); } catch { /* ya terminó */ } };
  for (let i = 0; i < 120; i++) {
    try { await fetch(`http://127.0.0.1:${port}/`); return apagar; } catch { await new Promise((r) => setTimeout(r, 1000)); }
  }
  apagar();
  throw new Error('next dev no respondió:\n' + log.join('').slice(-2000));
}

async function esperarCarga(page) {
  await page.waitForSelector('main', { timeout: 120000 });
  for (let i = 0; i < 100; i++) {
    const ocupado = await page.evaluate(() => /Cargando|Verificando|Comprobando/i.test(document.body.innerText));
    if (!ocupado) break;
    await page.waitForTimeout(300);
  }
  await page.evaluate(() => document.fonts.ready.then(() => undefined));
  await page.waitForTimeout(1200);
}

async function auditar(o) {
  const app = path.resolve(o.app || DEFAULT_APP);
  const port = Number(o.port || 3123);
  const out = path.resolve(o.out || 'axe-mock.json');
  const filtro = o.rutas ? new RegExp(o.rutas) : null;
  const API = 'http://127.0.0.1:9';
  const req = require('module').createRequire(path.join(app, 'package.json'));
  const { chromium } = req('@playwright/test');
  const AxeBuilder = req('@axe-core/playwright').default;
  const axeVersion = req('axe-core/package.json').version;

  const apagar = await levantarServidor(app, port, API);
  const cerrar = () => { apagar(); process.exit(130); };
  process.on('SIGINT', cerrar);
  process.on('SIGTERM', cerrar);
  const browser = await chromium.launch(process.env.CHROMIUM_PATH ? { executablePath: process.env.CHROMIUM_PATH } : {});
  const resultados = [];
  try {
    for (const [vp, viewport] of Object.entries(VIEWPORTS)) {
      for (const [rol, ruta] of RUTAS.filter(([, r]) => !filtro || filtro.test(r))) {
        const yo = SESIONES[rol];
        const role = 'ROLE_' + rol.toUpperCase();
        const ctx = await browser.newContext({ viewport, reducedMotion: 'reduce' });
        await ctx.addInitScript(([t, e, r, id, n]) => {
          localStorage.setItem('auth_token', t); localStorage.setItem('user_email', e);
          localStorage.setItem('user_roles', r); localStorage.setItem('user_id', id); localStorage.setItem('user_nombre', n);
        }, [tokenFalso(yo.id, [role], yo.email), yo.email, JSON.stringify([role]), String(yo.id), yo.nombre]);
        await ctx.route(API + '/**', (r) => r.fulfill({ status: 200, contentType: 'application/json',
          body: JSON.stringify(respuesta(r.request().method(), new URL(r.request().url()).pathname)) }));
        const page = await ctx.newPage();
        const rec = { ruta, viewport: vp };
        try {
          await page.goto(`http://127.0.0.1:${port}${ruta}`, { waitUntil: 'load', timeout: 180000 });
          await esperarCarga(page);
          rec.rutaFinal = new URL(page.url()).pathname;
          const res = await new AxeBuilder({ page }).withTags(TAGS).analyze();
          rec.violaciones = res.violations.map((v) => ({ id: v.id, impacto: v.impact, nodos: v.nodes.length,
            ejemplos: v.nodes.slice(0, 3).map((n) => n.target.join(' ')) }));
          rec.nodos = res.violations.reduce((s, v) => s + v.nodes.length, 0);
          if (vp === 'escritorio') {
            rec.anchoTexto200 = await page.evaluate(async () => {
              document.documentElement.style.fontSize = '200%';
              await new Promise((r) => setTimeout(r, 400));
              const w = document.documentElement.scrollWidth;
              document.documentElement.style.fontSize = '';
              return w;
            });
          }
        } catch (e) {
          rec.error = String(e.message).split('\n')[0];
        }
        resultados.push(rec);
        console.log(`${vp.padEnd(10)} ${ruta.padEnd(38)} ${rec.error ? 'ERROR ' + rec.error
          : rec.nodos + ' ' + rec.violaciones.map((v) => v.id + 'x' + v.nodos).join(',')}${rec.anchoTexto200 ? ' ancho200=' + rec.anchoTexto200 : ''}`);
        await ctx.close();
      }
    }
  } finally {
    await browser.close();
    apagar();
  }
  fs.writeFileSync(out, JSON.stringify({ app, axeVersion, tags: TAGS, viewports: VIEWPORTS, resultados }, null, 2));
  console.log('Resultado:', out);
}

function comparar(o) {
  const antes = JSON.parse(fs.readFileSync(o.antes, 'utf8'));
  const despues = JSON.parse(fs.readFileSync(o.despues, 'utf8'));
  const clave = (r) => r.viewport + ' ' + r.ruta;
  const mapaDespues = new Map(despues.resultados.map((r) => [clave(r), r]));
  const resumir = (r) => r && (r.error ? { error: r.error }
    : { nodos: r.nodos, violaciones: Object.fromEntries(r.violaciones.map((v) => [v.id, v.nodos])) });
  const filas = antes.resultados.map((a) => {
    const d = mapaDespues.get(clave(a));
    const fila = { ruta: a.ruta, viewport: a.viewport, antes: resumir(a), despues: resumir(d) };
    if (a.viewport === 'escritorio') fila.anchoTexto200 = { antes: a.anchoTexto200 ?? null, despues: d?.anchoTexto200 ?? null };
    return fila;
  });
  const total = (lado, vp) => filas.filter((f) => f.viewport === vp).reduce((s, f) => s + (f[lado]?.nodos ?? 0), 0);
  const sobrepasa = (lado) => filas.filter((f) => f.anchoTexto200 && f.anchoTexto200[lado] > 1280).map((f) => f.ruta);
  const resumen = {
    issue: 114,
    generado: new Date().toISOString(),
    metodo: 'axe-core con datos simulados (Testing/Accesibilidad/auditoria/axe-mock-114.cjs)',
    axeVersion: despues.axeVersion,
    tags: despues.tags,
    viewports: despues.viewports,
    refs: { antes: o['base-ref'] || null, despues: o['head-ref'] || null },
    totales: {
      nodosEscritorio: { antes: total('antes', 'escritorio'), despues: total('despues', 'escritorio') },
      nodosMovil: { antes: total('antes', 'movil'), despues: total('despues', 'movil') },
      rutasConViolaciones: {
        antes: new Set(filas.filter((f) => f.antes?.nodos > 0).map((f) => f.ruta)).size,
        despues: new Set(filas.filter((f) => f.despues?.nodos > 0).map((f) => f.ruta)).size,
      },
      rutasConScrollHorizontalTexto200: { antes: sobrepasa('antes'), despues: sobrepasa('despues') },
      errores: filas.filter((f) => f.antes?.error || f.despues?.error).length,
    },
    filas,
  };
  fs.mkdirSync(path.dirname(path.resolve(o.out)), { recursive: true });
  fs.writeFileSync(o.out, JSON.stringify(resumen, null, 2) + '\n');
  console.log(JSON.stringify(resumen.totales, null, 2));
}

const o = args(process.argv.slice(2));
const cmd = o._[0];
if (cmd === 'auditar') auditar(o).catch((e) => { console.error(e); process.exit(1); });
else if (cmd === 'comparar') comparar(o);
else {
  console.error('Uso: axe-mock-114.cjs auditar --app <dir> --out <json> | comparar --antes <json> --despues <json> --out <json>');
  process.exit(2);
}
