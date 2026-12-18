# Bidaia · Matematikak (Android)

[![Android CI](https://github.com/inigo9937-hash/Bidaia/actions/workflows/android-ci.yml/badge.svg)](https://github.com/inigo9937-hash/Bidaia/actions/workflows/android-ci.yml)

Aplicación Android nativa (Jetpack Compose) que envuelve la web **Matematikak**
(`https://matematikak.onrender.com/`) en un `WebView` con una experiencia de app real:
navegación, modo claro/oscuro, control de caché, diagnóstico de red y estados de
error honestos.

No es un simple navegador incrustado: el objetivo del proyecto es resolver los dos
problemas típicos de una *web app* sobre un hosting gratuito:

1. **Contenido obsoleto** por cachés intermedias (HTTP, disco y *Service Workers*).
2. **Arranque en frío** del servidor (Render duerme la instancia por inactividad),
   que deja la pantalla en blanco durante decenas de segundos.

---

## Características

### Actualización garantizada sin caché
Cada pulsación en **Actualizar** (y el arranque, si la opción está activa):

- Limpia la caché HTTP/disco del `WebView` (`clearCache(true)`).
- Purga el `CacheStorage` de los *Service Workers* activos.
- Recarga con `WebSettings.LOAD_NO_CACHE` y cabeceras
  `Cache-Control: no-cache, no-store, must-revalidate`, `Pragma: no-cache`, `Expires: 0`.
- Lanza en paralelo una sonda con **OkHttp** (`CacheControl.FORCE_NETWORK`) para
  verificar la respuesta real del servidor y registrar el código HTTP.

### Arranque en frío de Render
Si la página no termina de cargar tras ~2,5 s, la pantalla de carga cambia a
*«Despertando servidor en Render…»* en lugar de quedarse en blanco.

### Preferencia de arranque respetada
El interruptor **«Actualizar al abrir la app»** (persistido con *DataStore*) decide
si el arranque fuerza una recarga sin caché o hace una carga normal con la política
de caché del `WebView`. Si está desactivado, el arranque es más rápido.

### Monitorización de red en tiempo real
`ConnectivityManager.NetworkCallback` detecta cambios de conexión y muestra una
pantalla de respaldo con reintento cuando no hay internet.

### Panel de estado y diagnóstico (`SyncStatusSheet`)

- Hora exacta de la última sincronización en vivo y respuesta HTTP del servidor.
- Nº de recargas sin caché realizadas en la sesión.
- Interruptor persistente de actualización automática.
- Acciones: limpiar caché y recargar, abrir en navegador externo, **compartir el enlace**.

### WebView endurecido

- `allowFileAccess` y `allowContentAccess` **desactivados** (la web remota no puede
  leer ficheros locales ni *content providers*).
- Los enlaces `target="_blank"` y `window.open()` se reinyectan en el `WebView`
  principal, así que no se pierden.
- Esquemas no HTTP(S) (`tel:`, `mailto:`, `intent:`, …) se delegan al sistema.
- Inyección de depuración activada solo en builds `debug` (`chrome://inspect`).

### Idiomas (español · euskera · inglés)

- Español en `res/values` (idioma por defecto y respaldo), euskera en `res/values-eu` e inglés en
  `res/values-en`. La app sigue el idioma del sistema automáticamente.
- `res/xml/locales_config.xml` declarado en el manifiesto, así que en Android 13+ aparece en
  **Ajustes › Aplicaciones › Matematikak › Idioma** (selector de idioma por app).

### Diseño adaptable (Material Design 3)

- Modo claro y oscuro con tipografía personalizada (*Plus Jakarta Sans* y *JetBrains Mono*)
  e iconos adaptativos.
- `NavigationBar` inferior en móviles y `NavigationRail` lateral en pantallas ≥ 600 dp.
- Soporte del botón Atrás del sistema (`BackHandler`) mapeado al historial del visor.

---

## Arquitectura

MVVM con estado unidireccional sobre `StateFlow`:

```text
app/src/main/java/com/example/
├── MainActivity.kt                        # Entry point + enableEdgeToEdge()
├── data/
│   ├── NetworkSyncMonitor.kt              # Conectividad en vivo y sonda OkHttp FORCE_NETWORK
│   └── SyncPreferencesRepository.kt        # DataStore Preferences
└── ui/
    ├── MatematikakScreen.kt                # UI adaptable (cabecera, nav bar/rail, overlays)
    ├── MatematikakViewModel.kt             # Estado de UI, refresco, sonda y navegación
    ├── components/
    │   ├── MatematikakWebView.kt           # WebView configurado + control de caché
    │   └── SyncStatusSheet.kt              # Hoja de diagnóstico y ajustes
    └── theme/                              # Color.kt · Theme.kt · Type.kt

app/src/main/res/
├── values/strings.xml                      # Español (por defecto y respaldo)
├── values-eu/strings.xml                   # Euskera
├── values-en/strings.xml                   # Inglés
└── xml/locales_config.xml                  # Idiomas ofrecidos al selector del sistema
```

Flujo de una actualización:

```text
Usuario → ViewModel.forceRefresh()
            ├─ marca estado SYNCING y despacha PendingWebAction(FORCE_REFRESH)
            ├─ programa el aviso "despertando servidor" (2,5 s)
            └─ sondea el servidor con OkHttp (FORCE_NETWORK)
PendingWebAction → MatematikakWebView (update)
            ├─ clearCache(true) + LOAD_NO_CACHE + purga de CacheStorage
            └─ loadUrl(url, cabeceras no-cache)
onPageFinished → ViewModel registra timestamp/HTTP y fija estado SYNCED
```

---

## Stack

| Elemento | Valor |
| --- | --- |
| Lenguaje / UI | Kotlin + Jetpack Compose (Material 3) |
| Application ID | `com.aistudio.matematikak.vkmzqp` |
| Versión | `1.0` (`versionCode = 1`) |
| Min / Target SDK | 24 / 36 |
| Build | Gradle 9.3.1 · AGP 9.1.1 (Kotlin integrado) |
| Librerías | OkHttp, DataStore Preferences, Coroutines, Lifecycle Compose |
| Tests | JUnit4, Robolectric, Compose UI Test, Espresso |
| Idiomas | Español (por defecto), euskera, inglés |
| URL base | `https://matematikak.onrender.com/` |

Permisos declarados (`AndroidManifest.xml`): `INTERNET` y `ACCESS_NETWORK_STATE`.
No se solicitan permisos de almacenamiento, ubicación, cámara ni contactos.

---

## Vista previa de la UI

`preview/` contiene una maqueta navegable en un único HTML que recrea la app con los recursos
reales (paleta, tipografías y las 36 cadenas en es/eu/en): estados de carga, arranque en frío,
sin conexión, error, y la hoja de diagnóstico, con conmutador de idioma, tema y formato.

```bash
python3 -m http.server 8000 --directory preview   # → http://localhost:8000
```

Sirve para revisar diseño sin emulador. Los textos se regeneran desde los `strings.xml` con
`python3 preview/generate.py`; más detalles en [`preview/README.md`](preview/README.md).
Para probar la app de verdad, instala el APK de la *release* rolling:
<https://github.com/inigo9937-hash/Bidaia/releases/download/debug-latest/app-debug.apk>

---

## Compilación y pruebas

Requisitos: JDK 21 y Android SDK (API 36). No hace falta `local.properties` si
`ANDROID_HOME` está definido.

```bash
./gradlew assembleDebug          # APK de depuración
./gradlew :app:testDebugUnitTest # Tests JVM + Robolectric
./gradlew :app:lintDebug         # Android Lint
./gradlew bundleRelease          # AAB de lanzamiento (requiere firma)
```

> **Nota sobre la firma de depuración:** el build `debug` usa el keystore del proyecto
> (`debug.keystore`, en la raíz y fuera del repositorio). Si no existe, genéralo una vez:
>
> ```bash
> keytool -genkeypair -v -keystore debug.keystore -storepass android -keypass android \
>   -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
>   -dname "CN=Android Debug,O=Android,C=US"
> ```
>
> La CI (`.github/workflows/android-ci.yml`) lo genera automáticamente.

Para firmar *release* localmente, define `KEYSTORE_PATH`, `STORE_PASSWORD` y
`KEY_PASSWORD` (o usa el flujo de firma de AI Studio).

---

## Integración continua

`.github/workflows/android-ci.yml` compila el APK de depuración, ejecuta los tests
unitarios y pasa Android Lint en cada *push* y *pull request*, y publica los informes
como artefactos.

El APK de depuración queda adjunto como artefacto `matematikak-debug-apk` (14 días), así
que se puede instalar en un móvil sin montar el toolchain en local:

```bash
gh run download --repo inigo9937-hash/Bidaia --name matematikak-debug-apk
adb install -r app-debug.apk
```

---

## Hoja de ruta

- Tests de instrumentación para el flujo de refresco (hoy solo smoke test).
- Sustituir las dos fuentes de la URL base (constante Kotlin + recurso) por una única
  fuente de configuración (protegida hoy por `BaseUrlContractTest`).
- Soporte opcional de descargas dentro de la app y selector de ficheros.
