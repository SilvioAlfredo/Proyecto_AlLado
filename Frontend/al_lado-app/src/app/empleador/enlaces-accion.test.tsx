import { describe, expect, it, vi } from 'vitest';
import type { ComponentType } from 'react';
import { render, screen, within } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import AnunciosPage from './anuncios/page';
import NuevoAnuncioPage from './anuncios/nuevo/page';
import ContratosPage from './contratos/page';
import DashboardPage from './dashboard/page';
import FavoritosPage from './favoritos/page';
import PlanPage from './plan/page';
import SolicitudPage from './solicitudes/[id]/page';
import SolicitudesPage from './solicitudes/page';
import NuevaSolicitudPage from './solicitudes/nueva/page';
import TrabajadoresPage from './trabajadores/page';

/**
 * #114 (ACC-05): las acciones de navegación del espacio empleador eran un <a>
 * que envolvía un <button> (interactivos anidados, mismo patrón que #118).
 * Cada acción debe ser un único enlace, sin un botón dentro.
 */
const persona = (id: number, nombre: string) => ({ id, nombre, email: `${nombre}@demo.com` });
const fecha = '2026-11-01T10:00:00';
const resumen = {
  id: 1,
  titulo: 'Pintura',
  contenido: 'Pintar',
  ubicacion: 'Córdoba',
  modalidad: 'PRESENCIAL',
  rangoSalarial: '1-2',
  activa: true,
  fechaCreacion: fecha,
};
const postulacion = (id: number, estado: string) => ({
  id,
  titulo: 'Propuesta',
  contenido: 'Tengo experiencia',
  fechaCreacion: fecha,
  autor: persona(21, 'juan'),
  estado,
  remuneracionPretendida: 100,
  oportunidadLaboral: resumen,
});

function datos(url: string): unknown {
  const ruta = url.split('?')[0];
  const tabla: [RegExp, unknown][] = [
    [/^\/empleadores\/7$/, { ...persona(7, 'emilia'), oportunidades: [resumen] }],
    [/^\/oportunidades\/1$/, { ...resumen, autor: persona(7, 'emilia'), etiquetas: [] }],
    [/^\/postulaciones$/, [postulacion(1, 'COMPLETADA')]],
    [/^\/suscripciones\/usuario\/7$/, { id: 1, usuario: persona(7, 'emilia'), nivel: 'PRO', fechaInicio: '2026-10-01' }],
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
  useAuth: () => ({
    user: { email: 'emilia@demo.com', roles: ['ROLE_EMPLEADOR'] },
    userId: 7,
    loading: false,
  }),
}));
vi.mock('next/navigation', () => ({
  useRouter: () => ({ push: vi.fn(), replace: vi.fn() }),
  useSearchParams: () => new URLSearchParams(),
  useParams: () => ({ id: '1' }),
  usePathname: () => '/empleador',
}));

const casos: [string, string, string, ComponentType][] = [
  ['anuncios', '+ Crear anuncio', '/empleador/anuncios/nuevo', AnunciosPage],
  ['anuncios/nuevo', 'Cancelar', '/empleador/anuncios', NuevoAnuncioPage],
  ['contratos', 'Valorar trabajo', '/empleador/valoraciones?trabajadorId=21', ContratosPage],
  ['dashboard', 'Buscar trabajadores', '/empleador/trabajadores', DashboardPage],
  ['dashboard', '+ Publicar una solicitud', '/empleador/solicitudes/nueva', DashboardPage],
  ['favoritos', 'Explorar trabajadores', '/empleador/trabajadores', FavoritosPage],
  ['plan', 'Registrar transferencia', '/empleador/transferencias', PlanPage],
  ['solicitudes/1', 'Editar solicitud', '/empleador/solicitudes/1/editar', SolicitudPage],
  ['solicitudes/1', 'Valorar trabajo', '/empleador/valoraciones?trabajadorId=21', SolicitudPage],
  ['solicitudes/1', 'Ver postulantes', '/empleador/candidatos?oportunidadId=1', SolicitudPage],
  ['solicitudes', '+ Nueva solicitud', '/empleador/solicitudes/nueva', SolicitudesPage],
  ['solicitudes', 'Ver postulantes', '/empleador/candidatos?oportunidadId=1', SolicitudesPage],
  ['solicitudes/nueva', 'Cancelar', '/empleador/solicitudes', NuevaSolicitudPage],
  ['trabajadores', 'Ver favoritos', '/empleador/favoritos', TrabajadoresPage],
];

describe('acciones de navegación del espacio empleador', () => {
  it.each(casos)('/empleador/%s: "%s" es un enlace a %s sin botón anidado', async (_ruta, nombre, href, Pagina) => {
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
