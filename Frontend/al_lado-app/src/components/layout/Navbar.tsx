'use client';

import { useQuery } from '@tanstack/react-query';
import Link from 'next/link';
import { useAuth } from '@/features/auth/hooks/useAuth';
import { buttonVariants } from '@/components/ui/button';
import { Bell } from 'lucide-react';
import { notificacionesService } from '@/features/notificaciones/services/notificacionesService';
import { notificacionesKeys } from '@/features/notificaciones/queryKeys';

export function Navbar() {
  const { user, userId } = useAuth();
  const notices = useQuery({
    queryKey: notificacionesKeys.contador(userId ?? 0),
    enabled: userId != null,
    queryFn: () => notificacionesService.noLeidas(userId!),
    staleTime: 30000,
  });
  const noLeidas = notices.data ?? 0;
  const contador = noLeidas > 9 ? '9+' : String(noLeidas);

  const getDashboardLink = () => {
    if (!user) return '/';
    if (user.roles?.includes('ROLE_ADMIN')) return '/admin/dashboard';
    if (user.roles?.includes('ROLE_EMPLEADOR')) return '/empleador/dashboard';
    if (user.roles?.includes('ROLE_TRABAJADOR')) return '/trabajador/dashboard';
    return '/';
  };

  return (
    <header className="border-b border-[#222] bg-[#0b0b0c] sticky top-0 z-30">
      <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 h-16 flex items-center justify-between">
        <Link href="/" className="flex items-center gap-2">
          <span className="flex h-9 w-9 items-center justify-center rounded-full bg-[#ffc107] text-black font-black text-lg">
            ◉
          </span>
          <span className="leading-none">
            <span className="block font-extrabold text-xl tracking-tight text-white">
              Al<span className="text-[#ffc107]">L</span>ado
            </span>
            <span className="block text-[10px] tracking-[0.2em] text-zinc-400">
              SERVICIOS LOCALES
            </span>
          </span>
        </Link>
        <nav
          aria-label="Navegación principal"
          className="flex items-center gap-2 sm:gap-4"
        >
          {user ? (
            <>
              <Link
                href="/"
                className="hidden sm:block text-sm text-zinc-400 hover:text-white transition"
              >
                Inicio
              </Link>
              <Link
                href="/foro"
                className="hidden sm:block text-sm text-zinc-400 hover:text-white transition"
              >
                Foro
              </Link>
              <Link
                href={
                  user?.roles.includes('ROLE_EMPLEADOR')
                    ? '/empleador/solicitudes/nueva'
                    : '/publicar'
                }
                className="hidden sm:inline-flex items-center rounded-full bg-[#ffc107] px-4 py-2 text-sm font-bold text-black hover:bg-[#eab308]"
              >
                + Publicar
              </Link>
            </>
          ) : (
            <>
              <Link
                href="/#oportunidades"
                className="hidden text-sm text-zinc-400 transition hover:text-white md:block"
              >
                Oportunidades
              </Link>
              <Link
                href="/#como-funciona"
                className="hidden text-sm text-zinc-400 transition hover:text-white lg:block"
              >
                Cómo funciona
              </Link>
            </>
          )}
          {user ? (
            <>
              <Link
                href={
                  user.roles?.includes('ROLE_ADMIN')
                    ? '/admin/reportes'
                    : user.roles?.includes('ROLE_EMPLEADOR')
                      ? '/empleador/notificaciones'
                      : '/trabajador/notificaciones'
                }
                className="relative rounded-full p-2 text-zinc-300 hover:text-[#ffc107]"
              >
                {/* Nombre en texto oculto (no aria-label) que incluye el
                    contador visible: WCAG 2.5.3, label-content-name-mismatch (#114) */}
                <Bell size={18} aria-hidden="true" />
                <span className="sr-only">
                  {user.roles.includes('ROLE_ADMIN')
                    ? 'Reportes de la comunidad'
                    : 'Notificaciones'}
                  {noLeidas > 0 && `, ${contador} sin leer`}
                </span>
                {noLeidas > 0 && (
                  <span
                    aria-hidden="true"
                    className="absolute -right-0.5 -top-0.5 flex h-4 min-w-4 items-center justify-center rounded-full bg-[#ffc107] px-1 text-[10px] font-black text-black"
                  >
                    {contador}
                  </span>
                )}
              </Link>
              <Link
                href={getDashboardLink()}
                aria-label={`${user.email?.split('@')[0]?.slice(0, 2)?.toUpperCase() || 'U'} - Mi panel`}
                title="Mi panel"
                className="flex h-10 w-10 items-center justify-center rounded-full bg-[#ffc107] text-sm font-black text-black transition hover:opacity-90"
              >
                {user.email?.split('@')[0]?.slice(0, 2)?.toUpperCase() || 'U'}
              </Link>
              <span className="hidden md:inline text-sm text-zinc-400">{user.email}</span>
            </>
          ) : (
            <>
              <Link
                href="/login"
                className={buttonVariants({ variant: 'ghost', size: 'sm' })}
              >
                Ingresar
              </Link>
              <Link
                href="/register"
                className={buttonVariants({ size: 'sm' })}
              >
                Sumate
              </Link>
            </>
          )}
        </nav>
      </div>
    </header>
  );
}
