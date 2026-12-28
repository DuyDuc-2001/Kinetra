package local.kinetra.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

internal const val INITIAL_PERMISSIONS_REQUESTED = "initial_runtime_permissions_requested_v1"

/** Only dangerous permissions actually used by this app. Photo Picker/SAF and
 * app-private storage need no broad storage permission, including on API 26. */
internal fun initialPermissions(sdk: Int, hasCamera: Boolean, hasMicrophone: Boolean,
    granted: Set<String>): List<String> = buildList {
    if (Manifest.permission.ACCESS_FINE_LOCATION !in granted) {
        // Android 12+ requires coarse and fine together, including a precise upgrade.
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
    }
    if (hasCamera && Manifest.permission.CAMERA !in granted) add(Manifest.permission.CAMERA)
    if (hasCamera && hasMicrophone && Manifest.permission.RECORD_AUDIO !in granted) add(Manifest.permission.RECORD_AUDIO)
    if (sdk >= 33 && Manifest.permission.POST_NOTIFICATIONS !in granted) add(Manifest.permission.POST_NOTIFICATIONS)
}

internal fun missingInitialPermissions(context: Context): List<String> {
    val possible = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
    val granted = possible.filter { ContextCompat.checkSelfPermission(context,it) == PackageManager.PERMISSION_GRANTED }.toSet()
    return initialPermissions(Build.VERSION.SDK_INT,
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY),
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_MICROPHONE),granted)
}
