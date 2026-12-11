package app.meraki.ui

import app.meraki.core.model.Species
import app.meraki.designsystem.SpeciesArt
import org.junit.Test
import org.junit.Assert.assertEquals

/** As chaves do domínio e as do desenho têm de andar juntas: espécie sem desenho vira "goiabeira" em silêncio. */
class SpeciesKeysTest {
    @Test fun everySpeciesHasADrawingKey() {
        assertEquals(Species.entries.map { it.key }.toSet(), SpeciesArt.keys.toSet())
        assertEquals(Species.entries.size, SpeciesArt.keys.size)
    }
}
