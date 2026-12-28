import { describe, expect, it, vi } from 'vitest';
import type { ComponentType } from 'react';
import { render, screen, within } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import ComunicadosPage from './comunicados/page';
import DashboardPage from './dashboard/page';
import DonacionesPage from './donaciones/page';
import EmpresasPage from './empresas/page';
import ForoPage from './foro/page';
import OportunidadesPage from './oportunidades/page';
import NuevoAdministradorPage from './personas/administradores/nuevo/page';
import PersonasPage from './personas/page';
import PublicidadPage from './publicidad/page';
import ReportesPage from './reportes/page';
import SuscripcionesPage from './suscripciones/page';

/**
 * #114 (ACC-05): las acciones de navegación del panel admin eran un <a> que
 * envolvía un <button> (dos elementos interactivos anidados, mismo patrón que
 * #118). Cada acción debe ser un único enlace, sin un botón dentro.
 */
const persona = (id: number, nombre: string) => ({ id, nombre, email: `${nombre}@demo.com` });
const fecha = '2026-11-01T10:00:00';
const oportunidad = {
  id: 1,
  titulo: 'Pintura',
  contenido: 'Pintar',
  ubicacion: 'Córdoba',
  modalidad: 'PRESENCIAL',
  rangoSalarial: '1-2',
  activa: true,
  fechaCreacion: fecha,
  autor: persona(7, 'emilia'),
  etiquetas: [],
};
const pagina = (content: unknown[]) => ({ content, page: 0, totalPages: 1, totalElements: content.length });

function datos(url: string): unknown {
  const ruta = url.split('?')[0];
  const tabla: [RegExp, unknown][] = [
    [/^\/api\/admin\/dashboard\/metrics$/, {
      totalIngresos: '$ 1', metricContratos: 1, metricTrabajadores: 1, metricAvg: '4',
      dineroComunidad: '$ 1', trabajosCompletados: 1, tendencias: [],
    }],
    [/^\/api\/admin\/comunicados$/, pagina([
      { id: 1, titulo: 'Aviso', contenido: 'Texto', alcance: 'TODOS', fechaEmision: fecha, emisor: persona(1, 'ada') },
    ])],
    [/^\/api\/admin\/donaciones$/, pagina([
      { id: 1, monto: 10, estado: 'PENDIENTE', fechaDonacion: fecha, usuario: persona(7, 'emilia') },
    ])],
    [/^\/api\/admin\/empresas$/, pagina([
      { id: 7, empleador: persona(7, 'emilia'), perfil: { id: 70, nombreEmpresa: 'Obras', verificado: false } },
    ])],
    [/^\/api\/admin\/oportunidades$/, pagina([oportunidad])],
    [/^\/api\/admin\/publicidades$/, pagina([
      { id: 1, titulo: 'Promo', activa: true, fechaInicio: '2026-10-01', fechaFin: '2026-12-31', anunciante: persona(7, 'emilia') },
    ])],
    [/^\/api\/admin\/reportes$/, pagina([
      { id: 1, motivo: 'SPAM', estado: 'PENDIENTE', fechaCreacion: fecha, reportante: persona(2, 'juan'), reportado: persona(3, 'pedro') },
    ])],
    [/^\/api\/admin\/suscripciones$/, pagina([
      { id: 1, usuario: persona(7, 'emilia'), nivel: 'PRO', fechaInicio: '2026-10-01', fechaFin: '2026-12-01', activa: true, vigente: true },
    ])],
    [/^\/api\/admin\/(foro|valoraciones)$/, pagina([])],
    [/^\/trabajadores$/, [{ ...persona(21, 'juan'), habilitado: true }]],
  ];
  return tabla.find(([patron]) => patron.test(ruta))?.[1] ?? [];
}

vi.mock('@/lib/api', () => {
  const api = {
    get: vi.fn(async (url: string) => ({ data: datos(url) })),
    post: vi.fn(async () => ({ data: {} })),
    put: vi.fn(async () => ({ data: {} })),
    patch: vi.fn(async () => ({ data: {} })),
    delete: vi.fn(async () => ({ data: {} })),
  };
  return { default: api, api };
});
vi.mock('@/features/auth/hooks/useAuth', () => ({
  useAuth: () => ({ user: { email: 'ada@demo.com', roles: ['ROLE_ADMIN'] }, userId: 1, loading: false }),
}));
vi.mock('next/navigation', () => ({
  useRouter: () => ({ push: vi.fn(), replace: vi.fn() }),
  useSearchParams: () => new URLSearchParams(),
  usePathname: () => '/admin',
}));

const casos: [string, string, string, ComponentType][] = [
  ['comunicados', 'Crear comunicado', '/admin/comunicados/nuevo', ComunicadosPage],
  ['dashboard', 'Explorar personas', '/admin/personas', DashboardPage],
  ['donaciones', 'Ver suscripciones', '/admin/suscripciones', DonacionesPage],
  ['donaciones', 'Verificar transferencia', '/admin/donaciones/1', DonacionesPage],
  ['empresas', 'Revisar empresa', '/admin/empresas/7', EmpresasPage],
  ['foro', 'Volver a Reportes', '/admin/reportes', ForoPage],
  ['oportunidades', 'Ver detalle', '/admin/oportunidades/1', OportunidadesPage],
  ['administradores/nuevo', 'Volver', '/admin/personas?rol=ADMIN', NuevoAdministradorPage],
  ['personas', 'Agregar administrador', '/admin/personas/administradores/nuevo', PersonasPage],
  ['personas', 'Ver ficha', '/admin/personas/trabajadores/21', PersonasPage],
  ['publicidad', 'Nueva publicidad', '/admin/publicidad/nueva', PublicidadPage],
  ['publicidad', 'Editar publicidad', '/admin/publicidad/1', PublicidadPage],
  ['reportes', 'Foro y valoraciones', '/admin/foro', ReportesPage],
  ['reportes', 'Ver detalle', '/admin/reportes/1', ReportesPage],
  ['suscripciones', 'Ver transferencias', '/admin/donaciones', SuscripcionesPage],
  ['suscripciones', 'Ver detalle', '/admin/suscripciones/1', SuscripcionesPage],
];

describe('acciones de navegación del panel admin', () => {
  it.each(casos)('/admin/%s: "%s" es un enlace a %s sin botón anidado', async (_ruta, nombre, href, Pagina) => {
    render(
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <Pagina />
      </QueryClientProvider>,
    );

    const enlace = await screen.findByRole('link', { name: nombre });

    expect(enlace).toHaveAttribute('href', href);
    expect(within(enlace).queryByRole('button')).not.toBeInTheDocument();
  });
});
