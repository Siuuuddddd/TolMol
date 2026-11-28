package com.tolmol.app
import com.tolmol.app.navigation.*
import androidx.navigation3.runtime.NavKey
import org.junit.Test
import org.junit.Assert.*
class MarketplaceBackStackTest {
    @Test fun shortcutPushAndPopRetainsAccountRoot() {
        val root=Home(MarketplaceTab.ACCOUNT)
        val stack=mutableListOf<NavKey>(root)
        stack.add(Home(MarketplaceTab.WATCHLIST))
        stack.add(ChatRoute("thread"))
        assertTrue(popMarketplaceStack(stack))
        assertEquals(Home(MarketplaceTab.WATCHLIST),stack.last())
        assertTrue(popMarketplaceStack(stack))
        assertEquals(listOf(root),stack)
        assertFalse(popMarketplaceStack(stack))
    }
}
