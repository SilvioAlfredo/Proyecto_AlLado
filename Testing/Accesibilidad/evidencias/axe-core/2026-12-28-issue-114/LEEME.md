# Evidencia axe-core — issue #114 (ACC-05)

Comparación antes/después del patrón repetido de violaciones axe en las pantallas de administración y empleador.

- **Antes:** `main` en `db09289` (sin los cambios de #114).
- **Después:** `d92dd4a` (`fix(a11y): cerrar los patrones repetidos de axe en admin y empleador`).
- **Herramientas:** Playwright, `@axe-core/playwright` y axe-core 4.14.0.
- **Etiquetas:** `wcag2a`, `wcag2aa`, `wcag21a`, `wcag21aa`, `wcag22aa` (WCAG 2.2 AA).
- **Viewports:** escritorio 1280x720 y móvil web 390x844.

## Resultado

| | Antes | Después |
|---|---:|---:|
| Nodos con violaciones, escritorio | 51 | 0 |
| Nodos con violaciones, móvil | 51 | 0 |
| Rutas con al menos una violación (de 34) | 34 | 0 |
| Rutas con scroll horizontal con texto al 200 % (1280 px) | 18 | 0 |
| Rutas que redirigieron o fallaron | 0 | 0 |

Antes del cambio, las violaciones eran estas:

- `label-content-name-mismatch` en todas las rutas: la campana de la Navbar tenía `aria-label` sin el contador visible.
- `color-contrast` en 9 rutas: `text-zinc-500` sobre fondo oscuro, con una relación de 3.59:1 a 3.71:1.

El detalle por ruta y viewport está en `resumen.json`:

- Ids de violación y cantidad de nodos, antes y después.
- `anchoTexto200`: el `scrollWidth` del documento con `font-size: 200%` en la raíz, a 1280 px. Un valor mayor a 1280 significa que hay scroll horizontal.

Cambios estructurales que axe no detecta, como un `<a>` que envuelve un `<button>` o un `<h2>` vacío, los cubren los tests de Vitest del commit.

## Rutas

Se auditaron 34 rutas:

- Las 16 rutas estáticas de `/admin/*`.
- Las 16 rutas estáticas de `/empleador/*`, sin contar el alias `/empleador/oportunidades`, que redirige a `/empleador/solicitudes`.
- `/trabajador/perfil` y `/trabajador/notificaciones`.

No se auditaron las rutas con `[id]`.

## Cómo se produjo

El script es `Testing/Accesibilidad/auditoria/axe-mock-114.cjs`. Para cada ruta y viewport hace lo siguiente:

1. Levanta `next dev --webpack` en el frontend indicado y lo apaga al terminar.
2. Inyecta una sesión falsa en `localStorage` según el rol de la ruta: `auth_token` (un JWT sin firma válida, con `uid`), `user_email`, `user_roles`, `user_id` y `user_nombre`.
3. Responde todas las llamadas a la API con datos simulados fijos mediante Playwright `route`. Cada lista trae dos elementos, con estados mixtos.
4. Espera a que desaparezcan los textos de carga y corre axe.

Para reproducirlo, desde la raíz del repositorio, con las dependencias del frontend instaladas:

```bash
# "Antes": copia de db09289 que usa el node_modules del frontend actual
BASE=$(mktemp -d)
git archive db09289 Frontend/al_lado-app | tar -x -C "$BASE"
ln -s "$PWD/Frontend/al_lado-app/node_modules" "$BASE/Frontend/al_lado-app/node_modules"
node Testing/Accesibilidad/auditoria/axe-mock-114.cjs auditar --app "$BASE/Frontend/al_lado-app" --out /tmp/antes.json

# "Después": el frontend del checkout actual
node Testing/Accesibilidad/auditoria/axe-mock-114.cjs auditar --app Frontend/al_lado-app --out /tmp/despues.json

# Resumen
node Testing/Accesibilidad/auditoria/axe-mock-114.cjs comparar \
  --antes /tmp/antes.json --despues /tmp/despues.json \
  --base-ref db09289 --head-ref "$(git rev-parse --short HEAD)" \
  --out Testing/Accesibilidad/evidencias/axe-core/2026-12-28-issue-114/resumen.json
```

Opciones:

- `--port`: puerto del servidor. Por defecto es 3123 y debe estar libre.
- `--rutas <regex>`: limita las rutas auditadas.
- `CHROMIUM_PATH`: ejecutable de Chromium, si la versión instalada no coincide con la que espera Playwright. Esta corrida usó `chromium_headless_shell-1260`.

## Límites

- **Los datos son simulados.** No reflejan contenidos reales: textos largos, listas vacías o errores del backend pueden producir otras violaciones.
- **Solo se revisa la vista inicial de cada ruta.** No se abren modales ni menús desplegados, no se generan errores de formulario y no se auditan las rutas con `[id]`.
- **Servidor de desarrollo.** Se usa `next dev` y no una build de producción.
- **Texto al 200 %.** Se mide duplicando el tamaño de fuente de la raíz, que es más exigente que el zoom del navegador. No sustituye una prueba manual de 1.4.4 ni de 1.4.10.
- **Alcance de axe.** Solo detecta una parte de WCAG. Un resultado de 0 violaciones no certifica conformidad, y los resultados `incomplete` requieren revisión manual.
- **No reemplaza la suite oficial.** La suite de `Testing/Accesibilidad` (`node auditar.mjs`, ver `../../../LEEME.md`) audita contra el sistema real: necesita frontend, backend y PostgreSQL encendidos y sesiones guardadas con `node auditar.mjs sesion <rol>`. Esta evidencia la complementa cuando no hay backend ni cuentas de prueba disponibles.
