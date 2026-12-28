import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, within } from '@testing-library/react';
import AdminUsuariosPage from './page';
import { trabajadorService } from '@/features/usuario/services/trabajadorService';
import { empleadorService } from '@/features/usuario/services/empleadorService';

/** #116 (scrollable-region-focusable) en /admin/usuarios. */
vi.mock('@/features/usuario/services/trabajadorService', () => ({
  trabajadorService: { obtenerTodos: vi.fn() },
}));
vi.mock('@/features/usuario/services/empleadorService', () => ({
  empleadorService: { obtenerTodos: vi.fn() },
}));
vi.mock('@/features/usuario/services/usuariosService', () => ({
  usuariosService: { habilitar: vi.fn(), deshabilitar: vi.fn() },
}));

describe('AdminUsuariosPage', () => {
  beforeEach(() => {
    vi.mocked(trabajadorService.obtenerTodos).mockResolvedValue([
      { id: 3, nombre: 'Tito', email: 'tito@demo.com' },
    ] as never);
    vi.mocked(empleadorService.obtenerTodos).mockResolvedValue([]);
  });

  it('la tabla desplazable es una región con nombre y alcanzable con el teclado', async () => {
    render(<AdminUsuariosPage />);

    const region = await screen.findByRole('region', { name: 'Tabla de usuarios' });

    expect(region).toHaveAttribute('tabindex', '0');
    expect(region).toContainElement(screen.getByRole('table'));
    expect(await screen.findByText('tito@demo.com')).toBeInTheDocument();
  });

  it('"Ver" es un enlace a la ficha, sin un botón anidado (#114)', async () => {
    vi.mocked(empleadorService.obtenerTodos).mockResolvedValue([
      { id: 5, nombre: 'Emi', email: 'emi@demo.com' },
    ] as never);
    render(<AdminUsuariosPage />);

    const enlaces = await screen.findAllByRole('link', { name: 'Ver' });

    expect(enlaces.map((enlace) => enlace.getAttribute('href'))).toEqual([
      '/admin/usuarios/3',
      '/admin/usuarios/5',
    ]);
    for (const enlace of enlaces) {
      expect(within(enlace).queryByRole('button')).not.toBeInTheDocument();
    }
    expect(screen.getAllByRole('button', { name: 'Bloquear' })).toHaveLength(2);
  });

  it('el buscador tiene nombre accesible', async () => {
    render(<AdminUsuariosPage />);

    expect(
      await screen.findByRole('textbox', { name: 'Buscar usuarios por nombre o email' }),
    ).toBeInTheDocument();
  });
});
