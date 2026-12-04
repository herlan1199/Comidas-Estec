# Comidas Estec — Android nativo (Kotlin + Jetpack Compose)

## Configuración alineada con Asere Paga
- JDK 17
- Gradle Wrapper 8.10.2 (distribución `all`)
- Android Gradle Plugin 8.8.0
- Kotlin 2.0.21
- Jetpack Compose BOM 2025.02.00
- compileSdk / targetSdk 35
- minSdk 26 (se conserva el mínimo original de Comidas Estec)
- Release con R8 (minify) y reducción de recursos
- Flujo Codemagic para generar APK Release

## Compilar
Desde Android Studio abre la carpeta raíz, donde está `settings.gradle.kts`, y usa JDK 17.

Windows:
```bat
gradlew.bat --no-daemon clean :app:assembleRelease
```

Linux/macOS:
```sh
chmod +x gradlew
./gradlew --no-daemon clean :app:assembleRelease
```

El APK se genera en:
`app/build/outputs/apk/release/app-release.apk`

## Firma
Se generó un keystore independiente para Comidas Estec en:
`keystore/comidas-estec-release.keystore`

Credenciales actuales de esta configuración:
- store/key password: `android`
- alias: `comidasestec`

Conserva este keystore y sus credenciales para todas las actualizaciones publicadas de esta aplicación. Si se pierde o se cambia, no podrás actualizar la instalación existente con la misma identidad de firma.

## Identidad de la aplicación
- Nombre visible: Comidas Estec
- applicationId / namespace: `com.bisnes.food` (se conserva para no alterar los identificadores internos del proyecto original).

## Nota de validación
La estructura y los archivos de configuración se revisaron estáticamente y el wrapper oficial se tomó del proyecto de referencia. No se ha certificado una compilación completa ni se han ejecutado pruebas en dispositivo en este entorno. La primera compilación necesita descargar Gradle 8.10.2 y las dependencias si no están en caché.
