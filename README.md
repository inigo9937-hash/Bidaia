# Bidaia (Android)

---

## Características principales

- **Actualización garantizada sin caché:** Cada pulsación en **Actualizar** (o al iniciar la app si está activada la opción):
  - Limpia la caché HTTP/disco del `WebView` (`clearCache(true)`).
  - Purga el `CacheStorage` de *Service Workers* activos.
  - Fuerza la recarga en modo `WebSettings.LOAD_NO_CACHE` con cabeceras `Cache-Control: no-cache, no-store, must-revalidate`, `Pragma: no-cache` y `Expires: 0`.
  - Realiza una comprobación en vivo (`CacheControl.FORCE_NETWORK`) mediante **OkHttp** para verificar la respuesta del servidor.
- **Detección de arranque en frío de Render:** Si el servidor tarda en responder por inactividad, muestra un estado visual informando que se está despertando el servidor en lugar de dejar la pantalla en blanco.
- **Monitorización de red en tiempo real:** Usa `ConnectivityManager.NetworkCallback` para detectar cambios de conexión y mostrar una pantalla de respaldo clara con reintento cuando no hay internet.
- **Panel de estado y diagnóstico (`SyncStatusSheet`):**
  - Hora exacta de la última sincronización en vivo.
  - Código de estado HTTP y URL activa.
  - Interruptor persistente (*DataStore*) para activar o desactivar la actualización automática al abrir la app.
  - Botones para limpiar caché y recargar, abrir en navegador externo y compartir el enlace.
- **Diseño adaptable (Material Design 3):**
  - Modo claro y oscuro con tipografía personalizada (*Plus Jakarta Sans* y *JetBrains Mono*) e iconos adaptativos.
  - Barra de navegación inferior (`NavigationBar`) en móviles y barra lateral (`NavigationRail`) en pantallas anchas (`>= 600.dp`).
  - Navegación con soporte para botón Atrás del sistema (`BackHandler`), historial del visor web y descarga/apertura de enlaces externos.

---

## Arquitectura y estructura del proyecto

El proyecto sigue el patrón **MVVM** con flujo reactivo mediante `StateFlow`:

```text
app/src/main/java/com/example/
├── MainActivity.kt                        # Punto de entrada con enableEdgeToEdge()
├── data/
│   ├── NetworkSyncMonitor.kt              # Conectividad en vivo y sonda OkHttp FORCE_NETWORK
│   └── SyncPreferencesRepository.kt       # Persistencia con Jetpack DataStore Preferences
└── ui/
    ├── MatematikakScreen.kt               # Interfaz adaptable (TopBar, NavigationBar/Rail, overlays)
    ├── MatematikakViewModel.kt            # Estado de UI, lógica de actualización y control de acciones
    ├── components/
    │   ├── MatematikakWebView.kt          # Visor WebView configurado y control de caché/errores
    │   └── SyncStatusSheet.kt             # Hoja inferior con diagnóstico, ajustes y compartir
    └── theme/
        ├── Color.kt                       # Paleta Cobalt & Amber + tokens de estado
        ├── Theme.kt                       # MatematikakTheme (Light/Dark)
        └── Type.kt                        # Tipografía Plus Jakarta Sans & JetBrains Mono
Configuración técnica y permisos
Propiedad	Valor
Application ID	com.aistudio.matematikak.vkmzqp
Versión	1.0.0 (versionCode = 1)
Min SDK / Target SDK	24 / 36
URL base	https://matematikak.onrender.com/
Permisos declarados (AndroidManifest.xml)
android.permission.INTERNET
android.permission.ACCESS_NETWORK_STATE
No solicita permisos sensibles de almacenamiento, ubicación ni cámara. En el WebView, el acceso a archivos locales (allowFileAccess y allowContentAccess) está desactivado por seguridad.
Compilación y pruebas
Bash
# Compilar versión de depuración
./gradlew assembleDebug

# Ejecutar pruebas unitarias
./gradlew :app:testDebugUnitTest

# Ejecutar análisis estático (Android Lint)
./gradlew lint

# Generar Android App Bundle de lanzamiento (requiere firma configurada)
./gradlew bundleRelease
Para firmar compilaciones release localmente, define las variables de entorno KEYSTORE_PATH, STORE_PASSWORD y KEY_PASSWORD, o genera directamente el APK/AAB desde el menú de configuración de AI Studio.
