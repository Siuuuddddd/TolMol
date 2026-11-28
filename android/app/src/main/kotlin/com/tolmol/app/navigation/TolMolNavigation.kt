package com.tolmol.app.navigation

import com.tolmol.app.core.ui.components.*
import com.tolmol.app.core.ui.components.SteelBar
import com.tolmol.app.core.ui.components.SteelSystemBars
import com.tolmol.app.core.ui.theme.GameColors
import androidx.compose.foundation.background
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.koin.compose.viewmodel.koinViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.*
import androidx.navigation3.ui.NavDisplay
import com.tolmol.app.core.ui.*
import kotlinx.serialization.Serializable
import com.tolmol.app.feature.profile.presentation.*
import kotlinx.coroutines.launch
import java.time.Instant
import com.tolmol.app.feature.auth.domain.*
import com.tolmol.app.feature.auth.presentation.*
import com.tolmol.app.feature.location.presentation.*
import com.tolmol.app.feature.discovery.presentation.*
import com.tolmol.app.feature.bidding.presentation.*
import com.tolmol.app.feature.listing.presentation.*

import com.tolmol.app.feature.chat.presentation.*
import com.tolmol.app.feature.notification.presentation.*
import com.tolmol.app.feature.deal.presentation.*

@Serializable
enum class MarketplaceTab(val title: String) {
    DISCOVER("Home"), ACCOUNT("My TolMol"), SEARCH("Search"), ALERTS("Inbox"), LISTINGS("Selling"), BIDS("Bids"), CHAT("Chat"), DEALS("Deals"), WATCHLIST("Watchlist")
}

fun popMarketplaceStack(stack: MutableList<NavKey>): Boolean {
    if(stack.size<=1) return false
    stack.removeAt(stack.lastIndex)
    return true
}

@Serializable data class Home(val tab: MarketplaceTab) : NavKey
@Serializable data class AuctionRoute(val id: String, val category: String, val weight: String, val opening: String, val deadline: String) : NavKey
@Serializable data object ProfileRoute : NavKey
@Serializable data object EditProfileRoute : NavKey
@Serializable data object PublishRoute : NavKey
@Serializable data class OffersRoute(val id: String, val category: String, val status: String, val deadline: String) : NavKey
@Serializable data class ConversationsRoute(val listing: String) : NavKey
@Serializable data class ChatRoute(val id: String) : NavKey
@Serializable data class OpenChatRoute(val listing: String) : NavKey
@Serializable data class DealRoute(val id: String) : NavKey

@Composable
fun TolMolNavigation(auth: AuthViewModel = koinViewModel()) {
    val state by auth.state.collectAsStateWithLifecycle()
    var register by rememberSaveable { mutableStateOf(false) }
    var showForm by rememberSaveable { mutableStateOf(false) }
    val googleSignIn = rememberGoogleSignIn(auth)
    var fromAccount by rememberSaveable { mutableStateOf(false) }
    var modeTab by rememberSaveable { mutableStateOf<MarketplaceTab?>(null) }
    val role = state.role
    val account = state.account
    LaunchedEffect(account?.id) {
        if (account != null) {
            register = false
            showForm = false
        }
    }
    BackHandler(enabled = account == null && showForm && !state.loading) {
        auth.clearError()
        showForm = false
    }
    if (account == null && !showForm && !state.loading) {
        WelcomeScreen(
            state = state,
            viewModel = auth,
            signIn = {
                auth.clearError()
                // The primary sign-in action uses the Google account chooser.
                googleSignIn()
            },
            register = {
                auth.clearError()
                register = true
                showForm = true
            },
        )
        return
    }
    if (account == null && showForm) {
        AuthForm(state, register, auth) { auth.clearError(); register = !register }
        return
    }
    Box(Modifier.fillMaxSize().background(GameColors.Navy).safeDrawingPadding().imePadding()) {
        SteelSystemBars()
        when {
            account == null && state.loading && !showForm -> CircularProgressIndicator(Modifier.padding(24.dp))
            account == null -> AuthForm(state, register, auth) { auth.clearError(); register = !register }
            role == null -> CircularProgressIndicator(Modifier.padding(24.dp))
            else -> key(account.id, role) {
                val otherRole = account.roles.firstOrNull { it != role }
                MarketplaceNavigation(account, role, otherRole?.let { next -> { modeTab=null; fromAccount=false; auth.select(next) } }, { modeTab=null; fromAccount=false; auth.logout() }, modeTab,fromAccount) { tab, next, pushed -> modeTab=tab;fromAccount=pushed; auth.select(next) }
            }
        }
    }
}

@Composable
private fun MarketplaceNavigation(account: Account, role: Role, changeRole: (() -> Unit)?, logout: () -> Unit, initialTab: MarketplaceTab?, fromAccount: Boolean, changeMode: (MarketplaceTab, Role, Boolean) -> Unit) {
    val initial = Home(initialTab ?: if(role == Role.BUYER) MarketplaceTab.DISCOVER else MarketplaceTab.LISTINGS)
    val stack = rememberNavBackStack(*if(fromAccount) arrayOf(Home(MarketplaceTab.ACCOUNT),initial) else arrayOf(initial))
    val profile: ProfileViewModel=koinViewModel(key="profile-"+account.id)
    val profileState by profile.state.collectAsStateWithLifecycle()
    LaunchedEffect(profile) {profile.event(ProfileEvent.Refresh)}
    val snackbar=remember {SnackbarHostState()}
    val scope=rememberCoroutineScope()
    val back = { popMarketplaceStack(stack); Unit }
    val backNavigation=remember(stack) { BackNavigation(back) }
    val requestBack = { backNavigation.back() }
    BackHandler(stack.size>1,onBack=requestBack)
    var location by remember { mutableStateOf<Instant?>(null) }
    val navigate: (MarketplaceTab) -> Unit = { tab ->
        if(tab==MarketplaceTab.LISTINGS && role==Role.BUYER && Role.SELLER in account.roles) changeMode(tab,Role.SELLER,false)
        else if(tab in listOf(MarketplaceTab.DISCOVER,MarketplaceTab.SEARCH,MarketplaceTab.WATCHLIST) && role==Role.SELLER && Role.BUYER in account.roles) changeMode(tab,Role.BUYER,false)
        else { stack.clear(); stack.add(Home(tab)) }
    }
    val push: (MarketplaceTab) -> Unit = { tab ->
        if(tab==MarketplaceTab.LISTINGS && role==Role.BUYER && Role.SELLER in account.roles) changeMode(tab,Role.SELLER,true)
        else if(tab in listOf(MarketplaceTab.DISCOVER,MarketplaceTab.SEARCH,MarketplaceTab.WATCHLIST) && role==Role.SELLER && Role.BUYER in account.roles) changeMode(tab,Role.BUYER,true)
        else stack.add(Home(tab))
    }
    Scaffold(snackbarHost={SnackbarHost(snackbar)},bottomBar = {
        MarketplaceBottomBar((stack.firstOrNull() as? Home)?.tab ?: MarketplaceTab.DISCOVER,navigate)
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if(stack.size>1 && stack.lastOrNull() !is AuctionRoute && stack.lastOrNull() !is ChatRoute) {
                val title=when(val destination=stack.lastOrNull()) {
                    is Home -> destination.tab.title
                    ProfileRoute -> "Profile"
                    EditProfileRoute -> "Edit profile"
                    PublishRoute -> "Publish scrap"
                    is OffersRoute -> "Offers received"
                    is DealRoute -> "Pickup and settlement"
                    is ChatRoute -> "Messages"
                    else -> "Messages"
                }
                BrickTopBar(title,requestBack)
            } else if(stack.size==1 && (stack.lastOrNull() as? Home)?.tab != MarketplaceTab.ACCOUNT) {
            SteelBar {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                if (stack.size > 1) TextButton(back) { Text("Back") }
                else if (changeRole != null) TextButton(changeRole) {
                    Text(if (role == Role.BUYER) "Switch to selling" else "Switch to buying")
                }
                else Text(if (role == Role.BUYER) "Buyer mode" else "Seller mode", Modifier.padding(12.dp))
                TextButton(logout) { Text("Sign out") }
            }
            }
            }
            LocationStatus(role, koinViewModel()) { location = it }
            CompositionLocalProvider(LocalBackNavigation provides backNavigation,LocalPushedScreen provides (stack.size>1)) {
            NavDisplay(
                backStack = stack,
                modifier = Modifier.weight(1f),
                onBack = requestBack,
                entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
                entryProvider = entryProvider {
                    entry<Home> { route ->
                        when (route.tab) {
                            MarketplaceTab.DISCOVER -> if(role==Role.BUYER) DiscoveryScreen(koinViewModel(), location) { lot ->
                                stack.add(AuctionRoute(lot.id, lot.category, lot.weight.toPlainString(), lot.startingRate.toPlainString(), lot.deadline))
                            } else MyListingsScreen(koinViewModel(), {stack.add(PublishRoute)}, {push(MarketplaceTab.DEALS)}) {
                                stack.add(OffersRoute(it.id,it.category,it.status,it.deadline))
                            }
                            MarketplaceTab.SEARCH, MarketplaceTab.WATCHLIST -> {
                                if(role==Role.BUYER) DiscoveryScreen(koinViewModel(),location,
                                    startSearch=route.tab==MarketplaceTab.SEARCH,
                                    watchedOnly=route.tab==MarketplaceTab.WATCHLIST) { lot ->
                                    stack.add(AuctionRoute(lot.id,lot.category,lot.weight.toPlainString(),lot.startingRate.toPlainString(),lot.deadline))
                                }
                                else Screen("Search nearby scrap") {
                                    Text("Switch to buying to search nearby lots.")
                                    if(changeRole!=null) TextButton(changeRole) {Text("Switch to buying")}
                                }
                            }
                            MarketplaceTab.ACCOUNT -> MarketplaceAccountScreen(account,role,push,logout,
                                publish={stack.add(PublishRoute)},changeRole=changeRole,displayName=profileState.profile?.displayName.orEmpty(),openProfile={stack.add(ProfileRoute)})
                            MarketplaceTab.BIDS -> MyBidsScreen(koinViewModel()) { stack.add(DealRoute(it)) }
                            MarketplaceTab.LISTINGS -> MyListingsScreen(koinViewModel(), { stack.add(PublishRoute) }, {push(MarketplaceTab.DEALS)}) {
                                stack.add(OffersRoute(it.id, it.category, it.status, it.deadline))
                            }
                            MarketplaceTab.CHAT -> ConversationsScreen(koinViewModel(), account.id, null) { stack.add(ChatRoute(it.id)) }
                            MarketplaceTab.ALERTS -> InboxScreen(koinViewModel()) { stack.add(ChatRoute(it)) }
                            MarketplaceTab.DEALS -> DealsScreen(koinViewModel(), account.id, role == Role.SELLER) { stack.add(DealRoute(it)) }
                        }
                    }
                    entry<AuctionRoute> { lot ->
                        BiddingScreen(koinViewModel(), lot.id, lot.category, lot.weight, lot.opening, lot.deadline,
                            { stack.add(OpenChatRoute(lot.id)) },
                            { stack.add(DealRoute(lot.id)) }, details = koinViewModel(), recommendations = koinViewModel(),
                            onBack = requestBack, onSearch = {navigate(MarketplaceTab.SEARCH)},
                            onWatchlist = {push(MarketplaceTab.WATCHLIST)},
                            onRelatedLot = { next -> stack.add(AuctionRoute(next.id,next.category,next.weight.toPlainString(),next.startingRate.toPlainString(),next.deadline)) })
                    }
                    entry<ProfileRoute> {ProfileScreen(profile) {stack.add(EditProfileRoute)}}
                    entry<EditProfileRoute> {EditProfileScreen(koinViewModel(),requestBack) {updated ->
                        profile.updated(updated)
                        back()
                        scope.launch {snackbar.showSnackbar("Profile saved")}
                    }}
                    entry<PublishRoute> { PublishScreen(koinViewModel(), back) }
                    entry<OffersRoute> { lot ->
                        OffersScreen(koinViewModel(), lot.id, lot.category, lot.status, lot.deadline,
                            { stack.add(ConversationsRoute(lot.id)) },
                            { stack.add(DealRoute(lot.id)) })
                    }
                    entry<ConversationsRoute> { route ->
                        ConversationsScreen(koinViewModel(), account.id, route.listing) { stack.add(ChatRoute(it.id)) }
                    }
                    entry<ChatRoute> { route -> ChatThreadScreen(koinViewModel(), route.id, account.id,
                        viewLot={ thread -> thread.lot?.let { lot ->
                            if(account.id==thread.seller) stack.add(OffersRoute(lot.id,lot.category,lot.status,lot.deadline))
                            else stack.add(AuctionRoute(lot.id,lot.category,lot.weight,lot.startingRate,lot.deadline))
                        } },viewDeal={ thread -> stack.add(DealRoute(thread.listing)) }) }
                    entry<OpenChatRoute> { route ->
                        val vm: OpenChatViewModel = koinViewModel()
                        val state by vm.state.collectAsStateWithLifecycle()
                        LaunchedEffect(vm, route.listing) { vm.open(route.listing) }
                        LaunchedEffect(state.value) { state.value?.let { stack[stack.lastIndex] = ChatRoute(it.id) } }
                        Screen("Opening conversation") { ScreenFeedback(state) { vm.open(route.listing) } }
                    }
                    entry<DealRoute> { route -> DealScreen(koinViewModel(), route.id, account.id) { stack.add(ConversationsRoute(route.id)) } }
                },
            )
            }
        }
    }
}
