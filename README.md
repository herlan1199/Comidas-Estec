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

## Splash: hoja impresa
La impresora del splash imprime una hoja entera con el mismo formato del PDF del pedido (título, fecha y hora actuales, tabla de comedores × productos y totales generales). Los datos salen del cálculo real guardado en la app (hasta 7 comedores y 5 productos); si todavía no hay datos se imprime un pedido de ejemplo. La hoja (330 dp) es más angosta que la ranura de la impresora (352 dp).

## Flujo tras el splash y respaldo de platos
1. **Respaldo:** si no está concedido, se pide acceso a archivos (Android 11+: «Permitir gestionar todos los archivos»; Android 6–10: permiso de almacenamiento). Se puede omitir con «Ahora no» y activar después desde ⋮ → «Activar respaldo de platos».
2. **Primera vez (sin platos):** pantalla para registrar platos; «Continuar» se habilita con al menos uno.
3. **Con platos:** pantalla del menú del día → comedores con comensales → selección de platos del menú para cada comedor.

Los platos se guardan también en `Documents/ComidasEstec/platos.json` (fuera de la carpeta privada de la app), por lo que no se borran al desinstalar. Al reinstalar y conceder el acceso, los platos se recuperan solos (se agregan los que falten por nombre). El archivo solo guarda platos; menú y comedores siguen en el almacenamiento interno de la app.

## Variantes de platos (reemplazan la "norma extra de arroz")
- Al registrar o editar un plato se elige si se controla **por peso** o **por unidades** y se le pueden agregar **variantes** (nombre + cantidad), p. ej. Arroz blanco 230 g con las variantes «Arroz blanco extra» 360 g, «Arroz blanco plus» 400 g y «Arroz Prime» 115 g.
- En cada comedor, al marcar un plato con variantes se muestran sus opciones (la cantidad normal del plato y todas las variantes) y **solo se puede elegir una**. Sin elegir nada se usa la cantidad normal.
- Los resultados y el texto para compartir indican la variante elegida; los totales suman por plato.
- Los platos con variantes también van en el respaldo `Documents/ComidasEstec/platos.json`.
- No hay variantes automáticas: solo aparecen las que agregas a mano. La antigua norma extra de arroz se eliminó y no se migra.
- Cada variante tiene su propia unidad (peso o unidades), independiente de la del plato: p. ej. Frijol negro 200 g con la variante «Frijol extra» 2 unidades. Si un plato se usa en ambas unidades, los totales se muestran separados (kg y ud.).

## PDF del pedido
La primera columna de la tabla une comedor y comensales: «Comedor 1 - 296». Después van las columnas de cada plato y los totales generales. La hoja del splash usa el mismo formato.

## Historial de pedidos y avisos antes de calcular
- **Historial:** cada vez que se pulsa *Calcular* el pedido se guarda con su fecha y hora (hasta los últimos 50; si el pedido es idéntico al último solo se actualiza la fecha). Se abre desde ⋮ → «Historial de pedidos»; al tocar uno se ve el resultado con las opciones Texto, PDF e Imprimir (el PDF lleva la fecha original del pedido). Cada pedido se puede eliminar. El historial queda en el almacenamiento interno de la app (no va en el respaldo `platos.json`).
- **Bloqueos:** al pulsar *Calcular*, si algún comedor no tiene comensales o no tiene platos marcados, **no se calcula**: un diálogo indica cuáles son y hay que completarlos o eliminarlos.
- **Avisos:** si todo lo anterior está en orden, se revisa si hay platos marcados sin cantidad o platos repetidos en el menú. Se muestran en un diálogo con «Revisar» o «Calcular de todas formas».

## Distribución de comensales por plato

Cada plato seleccionado dentro de un comedor permite indicar cuántas personas lo consumirán. Si no se modifica el campo, se utiliza automáticamente el total de comensales del comedor. Los cálculos, el historial, el texto para compartir y el PDF conservan la cantidad asignada a cada plato. Los comedores y pedidos anteriores siguen siendo compatibles: los datos antiguos se interpretan usando el total general del comedor.
