package com.bisnes.food

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.ContextCompat
import java.io.File

/**
 * Respaldo de los platos en un archivo público (Documents/ComidasEstec/platos.json).
 * Al estar fuera de la carpeta privada de la app, el archivo NO se borra al desinstalar,
 * y al reinstalar se vuelve a leer para recuperar los platos.
 *
 * Acceso necesario:
 *  - Android 11+ (API 30+): "Permitir gestionar todos los archivos" (MANAGE_EXTERNAL_STORAGE).
 *  - Android 6 a 10: permiso de almacenamiento (WRITE_EXTERNAL_STORAGE).
 */
object BackupFile {
    private const val DIR_NAME = "ComidasEstec"
    private const val FILE_NAME = "platos.json"

    fun hasAccess(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
                PackageManager.PERMISSION_GRANTED
        }

    @Suppress("DEPRECATION")
    private fun file(): File = File(
        File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), DIR_NAME),
        FILE_NAME
    )

    /** Ruta legible para mostrar al usuario. */
    fun displayPath(): String = "Documents/$DIR_NAME/$FILE_NAME"

    /** Contenido del archivo, o null si no existe o no se puede leer. */
    fun read(): String? = runCatching {
        val f = file()
        if (f.exists()) f.readText() else null
    }.getOrNull()

    /** Escribe de forma segura (archivo temporal + renombrado). */
    fun write(text: String): Boolean = runCatching {
        val f = file()
        f.parentFile?.mkdirs()
        val tmp = File(f.parentFile, "$FILE_NAME.tmp")
        tmp.writeText(text)
        if (f.exists()) f.delete()
        tmp.renameTo(f)
    }.getOrDefault(false)

    /** Android 11+: abre la pantalla de Ajustes donde se concede el acceso a todos los archivos. */
    fun openAllFilesSettings(context: Context) {
        try {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}"))
            )
        } catch (_: Exception) {
            context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
        }
    }
}
