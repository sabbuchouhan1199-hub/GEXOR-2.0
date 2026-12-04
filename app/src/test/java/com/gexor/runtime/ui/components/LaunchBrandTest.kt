package com.gexor.runtime.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LaunchBrandTest {
    @Test fun labelFollowsVisibleMark() {
        assertEquals(352, brandLabelTop(200, 200, 8, 50, 800))
    }
    @Test fun skipsWhenShortWindowOrLargeTextCannotFit() {
        assertNull(brandLabelTop(200, 200, 8, 80, 400))
        assertNull(brandLabelTop(200, 0, 8, 50, 800))
    }
}
