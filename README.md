# Comidas-Estec

Proyecto Android nativo con Kotlin y Jetpack Compose.

## Requisitos
- JDK 17
- Android SDK 35
- Gradle 8.9 (el wrapper lo descarga automáticamente la primera vez)
- Android Gradle Plugin 8.7.3

## Generar el Gradle Wrapper (solo si falta el JAR)
En Windows, instala Gradle temporalmente y ejecuta `setup-gradle-wrapper.bat` desde la raíz. Esto genera `gradle/wrapper/gradle-wrapper.jar` y actualiza los scripts oficiales.

Después compila:
```bat
gradlew.bat clean :app:assembleDebug
gradlew.bat clean :app:assembleRelease
```

En Linux/macOS:
```sh
./gradlew clean :app:assembleRelease
```

APK Release: `app/build/outputs/apk/release/app-release.apk`

## Nota
El entorno de preparación no tuvo acceso de red para obtener el binario oficial `gradle-wrapper.jar`. Se incluye el resto de la estructura del wrapper y `setup-gradle-wrapper.bat`, pero hay que generar ese JAR una vez en una máquina con Gradle instalado. No se incluye un JAR inventado o no verificado.
