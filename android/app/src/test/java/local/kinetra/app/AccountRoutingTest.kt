package local.kinetra.app

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],manifest=Config.NONE,application=Application::class)
class AccountRoutingTest {
    private lateinit var base: Application
    @Before fun setup() {
        base = ApplicationProvider.getApplicationContext()
        base.getSharedPreferences("account-routing", 0).edit().clear().commit()
        base.getSharedPreferences("account_binding", 0).edit().clear().commit()
        AccountRouting.initialize(base)
    }
    @Test fun adoptionPreservesOldFilesButGivesGuestANewPrivateNamespace() {
        val legacy = AccountRouting.wrap(base)
        AccountRouting.select(base, "first", adoptGuest = true)
        AccountRouting.initialize(base)
        assertTrue(AccountRouting.matches(base,"first"))
        assertEquals(legacy.filesDir,AccountRouting.wrap(base).filesDir)
        AccountRouting.select(base,null);AccountRouting.initialize(base)
        assertNotEquals(legacy.filesDir,AccountRouting.wrap(base).filesDir)
    }
    @Test fun existingAccountCannotSilentlyAdoptAnotherGuestDiary() {
        AccountRouting.select(base,"first");AccountRouting.initialize(base)
        val own = AccountRouting.wrap(base).filesDir
        AccountRouting.select(base,null);AccountRouting.initialize(base)
        AccountRouting.select(base,"first",adoptGuest=true);AccountRouting.initialize(base)
        assertEquals(own,AccountRouting.wrap(base).filesDir)
    }
    @Test fun scopesSeparateFilesCacheDatabasesAndProfileButKeepIdentityGlobal() {
        val guest = AccountRouting.wrap(base)
        guest.getSharedPreferences("settings",0).edit().putString("profileDisplayName","Guest").commit()
        AccountRouting.select(base,"second");AccountRouting.initialize(base)
        val user = AccountRouting.wrap(base)
        assertNotEquals(guest.filesDir,user.filesDir);assertNotEquals(guest.cacheDir,user.cacheDir)
        assertNotEquals(guest.getDatabasePath("kinetra.db"),user.getDatabasePath("kinetra.db"))
        assertNull(user.getSharedPreferences("settings",0).getString("profileDisplayName",null))
        guest.getSharedPreferences("com.google.firebase.auth.test",0).edit().putString("identity","same").commit()
        assertEquals("same",user.getSharedPreferences("com.google.firebase.auth.test",0).getString("identity",null))
    }
    @Test fun sqliteOpenAndConfigurationContextKeepScopedPaths() {
        AccountRouting.select(base,"db-owner");AccountRouting.initialize(base)
        val user=AccountRouting.wrap(base)
        val database=user.openOrCreateDatabase("scope-check.db",0,null)
        assertEquals(user.getDatabasePath("scope-check.db").absolutePath,database.path)
        database.close()
        val localized=user.createConfigurationContext(android.content.res.Configuration(user.resources.configuration))
        assertEquals(user.filesDir,localized.filesDir)
        assertEquals(user.getDatabasePath("scope-check.db"),localized.getDatabasePath("scope-check.db"))
    }
    @Test fun oldContextPathsRemainImmutableAfterRoutingChanges() {
        val previous=AccountRouting.wrap(base);val file=previous.filesDir
        AccountRouting.select(base,"next");AccountRouting.initialize(base)
        assertEquals(file,previous.filesDir)
        assertNotEquals(file,AccountRouting.wrap(base).filesDir)
    }
}
