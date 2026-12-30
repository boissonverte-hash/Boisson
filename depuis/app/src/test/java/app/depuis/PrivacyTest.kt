package app.depuis

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Vérifie la promesse de confidentialité sur le manifeste final, bibliothèques comprises. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PrivacyTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `l'app ne demande aucune permission`() {
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        assertEquals(emptyList<String>(), info.requestedPermissions.orEmpty().toList())
    }

    @Test
    fun `la sauvegarde Google est desactivee`() {
        assertEquals(0, context.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP)
    }
}
