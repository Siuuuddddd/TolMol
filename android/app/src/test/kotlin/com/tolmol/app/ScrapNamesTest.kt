package com.tolmol.app

import com.tolmol.app.core.common.scrapDisplayName
import org.junit.Assert.assertEquals
import org.junit.Test

class ScrapNamesTest {
    @Test fun replacesTechnicalNamesAndPreservesUsefulProductTitles() {
        assertEquals("Newspaper",scrapDisplayName(null,"Smoke paper"))
        assertEquals("Newspaper",scrapDisplayName("PixelPaper5699 scrap lot","Paper"))
        assertEquals("Newspaper",scrapDisplayName("Bundled old newspapers","PAPER"))
        assertEquals("Old wooden chairs",scrapDisplayName("Old wooden chairs","FURNITURE"))
        assertEquals("Smoke detector casing",scrapDisplayName("Smoke detector casing","ELECTRONICS"))
        assertEquals("Metal scrap",scrapDisplayName("75324d12-06c9-84c2-dcbd-d0702c7a642b","METAL"))
        assertEquals("Scrap material",scrapDisplayName(null,"75324d12-06c9-84c2-dcbd-d0702c7a642b"))
    }
}
