package app.meraki.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.meraki.R
import app.meraki.ui.common.ptQuantity
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Plurais num aparelho em português do Brasil. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "pt-rBR")
class PluralsPtTest {
    private val res = ApplicationProvider.getApplicationContext<Context>().resources
    private fun q(id: Int, n: Int, vararg args: Any) = res.getQuantityString(id, ptQuantity(n), *args)

    @Test fun zeroIsPluralOneIsSingular() {
        // a regra do sistema põe o 0 no singular; o app corrige
        assertEquals("0 registro", res.getQuantityString(R.plurals.settings_tags_count, 0, 0))
        assertEquals("0 registros", q(R.plurals.settings_tags_count, 0, 0))
        assertEquals("1 registro", q(R.plurals.settings_tags_count, 1, 1))
        assertEquals("2 registros", q(R.plurals.settings_tags_count, 2, 2))
        assertEquals("0 de 0 devidos até hoje", q(R.plurals.week_score_line, 0, 0, 0))
        assertEquals("1 de 1 devido até hoje", q(R.plurals.week_score_line, 1, 1, 1))
        assertEquals("1 minuto restante", q(R.plurals.care_minutes_left, 1, 1))
    }
}
