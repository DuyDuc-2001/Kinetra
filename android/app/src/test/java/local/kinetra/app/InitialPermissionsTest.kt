package local.kinetra.app

import android.Manifest
import org.junit.Assert.*
import org.junit.Test

class InitialPermissionsTest {
    @Test fun requestsUsedPermissionsOnAndroid13WithoutBroadStorageOrBackgroundAccess() {
        val permissions = initialPermissions(33,true,true,emptySet())
        assertEquals(setOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS),permissions.toSet())
        assertEquals(permissions.size,permissions.distinct().size)
    }
    @Test fun preciseUpgradeIncludesCoarseAndSkipsUnsupportedHardwareOnOlderAndroid() {
        val permissions = initialPermissions(32,false,false,setOf(Manifest.permission.ACCESS_COARSE_LOCATION))
        assertEquals(listOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION),permissions)
    }
    @Test fun noPermissionDialogIsNeededWhenEverythingWasAlreadyGranted() {
        val granted=initialPermissions(36,true,true,emptySet()).toSet()
        assertTrue(initialPermissions(36,true,true,granted).isEmpty())
    }
}
