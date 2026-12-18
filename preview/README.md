# Vista previa de la UI

Maqueta navegable de la app en un único HTML: sirve para revisar diseño, textos y estados sin
montar el toolchain de Android ni un emulador.

**No es la app compilada.** Es una recreación con los recursos reales del proyecto:

| Real | Simulado |
| --- | --- |
| Paleta de `ui/theme/Color.kt` | Contenido de la web (marcador con *skeletons*) |
| Tipografías `plus_jakarta_sans.ttf` y `jetbrains_mono.ttf` | Tiempos de red |
| Las 36 cadenas de `values/`, `values-eu/` y `values-en/` | — |
| Estructura del header, navegación, overlays y hoja de estado | Historial de navegación |
| Cronómetro del aviso «Despertando servidor en Render…» (2,5 s) | — |

## Cómo verla

```bash
# desde la raíz del repositorio
python3 -m http.server 8000 --directory preview
# abre http://localhost:8000
```

En el móvil, abre esa misma URL (o instala el APK real, ver más abajo).

El panel de la izquierda permite cambiar idioma (es/eu/en), tema (claro/oscuro), formato
(móvil / tablet ≥600 dp) y estado (cargando, Render, listo, sin conexión, error). Pulsa
**Actualizar** dentro del móvil para ver el flujo completo de refresco sin caché.

## Sincronizar los textos

El bloque `const STR = {...}` se genera a partir de los `strings.xml` reales. Tras editar
cualquier traducción:

```bash
python3 preview/generate.py
```

## Publicarlo en GitHub Pages (opcional)

GitHub muestra los `.html` como código fuente, así que para tener una URL permanente hay que
activar Pages a mano: **Settings › Pages › Deploy from a branch**, rama `main`, carpeta `/ (root)`.
La página quedará en `https://<usuario>.github.io/Bidaia/preview/`.

> `assets/qr-preview.png` codifica la URL del entorno de desarrollo donde se creó la maqueta, así
> que caduca. Para regenerarlo:
>
> ```bash
> python3 -m pip install segno
> python3 -c "import segno; segno.make('https://<usuario>.github.io/Bidaia/preview/', error='m').save('preview/assets/qr-preview.png', scale=7, border=2)"
> ```

## APK real

`assets/qr-apk.png` apunta a la *release* rolling que publica la CI en cada push:

<https://github.com/inigo9937-hash/Bidaia/releases/download/debug-latest/app-debug.apk>
