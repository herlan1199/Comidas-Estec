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

## Funciones añadidas

- **Catálogo sencillo de productos:** cada producto se registra individualmente y se configura por peso o por unidades. No se incluyen recetas ni platos compuestos por varios ingredientes.
- **Informes PDF en tabla:** el informe presenta una fila por comedor y una columna por producto, además de comensales y totales generales.
- **Impresión Wi‑Fi:** desde la pantalla de resultados, el botón **Imprimir** abre el selector nativo de impresión de Android. Si el teléfono y la impresora están en la misma red Wi‑Fi y Android tiene instalado/activado un servicio compatible (por ejemplo, Mopria o el servicio del fabricante), se podrá seleccionar la impresora.
- **Interfaz:** botones, pestañas, tarjetas y acciones principales utilizan una presentación oscura con acento turquesa, bordes redondeados y jerarquía visual más clara.

La impresión depende del servicio de impresión instalado en el dispositivo y de la compatibilidad de la impresora; no se conecta directamente a cualquier impresora Wi‑Fi por una dirección IP.

## Flujo de uso (menú del día)
1. Tras el SplashScreen se abre la pantalla **Menú del día**: se marcan los productos disponibles hoy (del catálogo o registrando uno nuevo) y se confirma.
2. En la pantalla principal se agregan los **comedores** con su número de comensales.
3. Dentro de cada comedor se marca qué lleva **del menú** de hoy (también hay "Todo el menú" y la norma extra de arroz).
4. Al día siguiente la app vuelve a pedir el menú (con el anterior preseleccionado). El menú se puede editar en cualquier momento desde el menú ⋮ → "Menú del día".
