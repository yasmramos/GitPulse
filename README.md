# GitPulse

Cliente de GitHub para Android con exploración de repositorios, bandeja de notificaciones, tablero de trabajo y resúmenes de repositorios con IA (Firebase AI Logic / Gemini).

## Stack

- Kotlin + Jetpack Compose (Material 3), Navigation Compose
- Retrofit + Moshi + OkHttp (caché HTTP y caché de snapshots propia)
- Room (repositorios guardados) y SharedPreferences para ajustes
- Firebase AI Logic + App Check (opcional en local, ver más abajo)
- JobScheduler para el sondeo de notificaciones en segundo plano

## Estructura

```
app/src/main/java/com/example/
├── data/
│   ├── ai/          Prompts y streaming de Gemini
│   ├── local/       Cachés (HTTP, snapshots, README, offline), ajustes y Room
│   ├── model/       Modelos Moshi de la API de GitHub
│   ├── remote/      Retrofit, OAuth Device Flow y política de caché
│   └── util/        Deep links, formateadores y descargas
├── notifications/   JobService de sondeo, widget y atajos
└── ui/              Pantallas Compose (home, inbox, explore, detail, ai, settings)
```

## Compilar y probar

Requisitos: JDK 21 y Android SDK con `platforms;android-37.0` y `build-tools;37.0.0`.

```bash
echo "sdk.dir=/ruta/al/android-sdk" > local.properties
./gradlew :app:testDebugUnitTest   # tests unitarios + Robolectric
./gradlew :app:lintDebug           # análisis estático
./gradlew :app:assembleDebug       # APK de depuración
```

`google-services.json` es opcional en local: sin él la app arranca y las funciones de IA quedan deshabilitadas (el test de Firebase se omite). El flujo OAuth Device Flow requiere `GITHUB_CLIENT_ID` en `.env` o pegar el Client ID desde Ajustes.

## CI

`.github/workflows/build-test-apk.yml` compila y prueba en cada push/PR, publica el APK de depuración como artefacto y ejecuta Android Lint. Dependabot revisa semanalmente dependencias de Gradle y de GitHub Actions.

## Privacidad

- El token PAT, las cuentas guardadas y el Client ID OAuth viven en `gitpulse_secrets.xml`, excluido de la copia de seguridad en la nube y de la transferencia entre dispositivos.
- El contenido descargado de repositorios privados (`readme_cache`, `offline_repos`, `ai_chat_history.json`) tampoco se respalda.
- Al cerrar sesión o cambiar de cuenta se vacían las cachés HTTP, de snapshots y de README para no mezclar datos entre cuentas.
