package com.tolmol.app.feature.profile.presentation

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tolmol.app.core.ui.components.*
import com.tolmol.app.core.ui.theme.*
import com.tolmol.app.feature.profile.domain.*
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun memberSince(value: String?)=value?.let {
    runCatching {DateTimeFormatter.ofPattern("d MMM, yyyy",Locale.ENGLISH).withZone(ZoneOffset.UTC).format(Instant.parse(it))}.getOrNull()
} ?: "Not recorded"

@Composable
fun ProfileScreen(vm: ProfileViewModel,edit: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(vm) {vm.event(ProfileEvent.Refresh)}
    var tab by remember {mutableIntStateOf(0)}
    ProfileContent(state,tab,{tab=it},edit,{vm.event(ProfileEvent.Refresh)})
}

@Composable
private fun Avatar(name: String,modifier: Modifier=Modifier) {
    Box(modifier.size(88.dp).background(GameColors.Yellow,CircleShape)
        .border(GameDimens.Border,GameColors.Navy,CircleShape),contentAlignment=Alignment.Center) {
        Text(name.firstOrNull()?.uppercase().orEmpty(),style=MaterialTheme.typography.headlineLarge,color=GameColors.Navy)
    }
}

@Composable
private fun ProfileContent(state: ProfileUiState,tab: Int,select: (Int)->Unit,edit: ()->Unit,retry: ()->Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(GameDimens.Margin),
        verticalArrangement=Arrangement.spacedBy(GameDimens.Gap)) {
        val profile=state.profile
        if(state.loading && profile==null) SkeletonBrick(Modifier.fillMaxWidth().height(120.dp))
        if(profile!=null) {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(GameDimens.Gap)) {
                Avatar(profile.displayName)
                Column(Modifier.weight(1f)) {
                    Text(profile.displayName,style=MaterialTheme.typography.headlineMedium)
                    Text("Member since "+memberSince(profile.createdAt),style=MaterialTheme.typography.bodySmall,color=GameColors.Muted)
                }
            }
            BrickButton(edit,Modifier.fillMaxWidth(),tone=BrickTone.Outline) {Text("Edit profile")}
            Row(Modifier.fillMaxWidth()) {
                listOf("About","Activity").forEachIndexed { index,title ->
                    Column(Modifier.weight(1f)) {
                        TextButton({select(index)},Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text(title,color=GameColors.Navy)}
                        HorizontalDivider(thickness=3.dp,color=if(tab==index) GameColors.Yellow else GameColors.BorderLight)
                    }
                }
            }
            if(tab==0) {
                BrickCard(Modifier.fillMaxWidth()) {
                    Text(profile.bio?.takeIf {it.isNotBlank()} ?: "No bio yet",color=if(profile.bio.isNullOrBlank()) GameColors.Muted else GameColors.Navy)
                    Text("Location: Shared while using the app",style=MaterialTheme.typography.bodyMedium)
                    Text("Member since: "+memberSince(profile.createdAt),style=MaterialTheme.typography.bodyMedium)
                }
            } else if(state.activity!=null) {
                BrickCard(Modifier.fillMaxWidth()) {
                    ActivityStat("Active listings",state.activity.activeListings)
                    ActivityStat("Bids placed",state.activity.bidsPlaced)
                    ActivityStat("Completed deals",state.activity.completedDeals)
                }
            } else if(state.loading) SkeletonBrick(Modifier.fillMaxWidth())
        }
        if(state.error!=null) BrickCard(Modifier.fillMaxWidth()) {
            Text(state.error)
            BrickSecondaryButton(retry) {Text("Retry")}
        }
        BrickWallFooter(Modifier.fillMaxWidth())
    }
}

@Composable
private fun ActivityStat(label: String,value: Int) {
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
        Text(label,style=MaterialTheme.typography.bodyMedium)
        Text(value.toString(),style=MaterialTheme.typography.titleLarge)
    }
}

@Composable
fun EditProfileScreen(vm: EditProfileViewModel,back: ()->Unit,saved: (Profile)->Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val navigation=LocalBackNavigation.current
    var discard by remember {mutableStateOf(false)}
    val snackbar=remember {SnackbarHostState()}
    val scope=rememberCoroutineScope()
    DisposableEffect(navigation,state.dirty,state.loading) {
        navigation?.intercept=if(state.loading) ({}) else if(state.dirty) ({discard=true}) else null
        onDispose {navigation?.intercept=null}
    }
    LaunchedEffect(state.saved) {state.saved?.let(saved)}
    if(discard) PixelDialog(onDismissRequest={discard=false},title={Text("Discard changes?")},
        confirmButton={TextButton({discard=false;navigation?.pop?.invoke()}) {Text("Discard")}},
        dismissButton={TextButton({discard=false}) {Text("Keep editing")}})
    Box(Modifier.fillMaxSize()) {
        EditProfileContent(state,vm::event,back,{scope.launch {snackbar.showSnackbar("Profile photos are coming soon")}})
        SnackbarHost(snackbar,Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun EditProfileContent(state: EditProfileUiState,event: (EditProfileEvent)->Unit,back: ()->Unit,avatar: ()->Unit) {
    var rename by remember {mutableStateOf(false)}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(GameDimens.Margin),
        verticalArrangement=Arrangement.spacedBy(GameDimens.Gap)) {
        if(state.original==null && state.loading) SkeletonBrick(Modifier.fillMaxWidth())
        if(state.original!=null) {
            BrickCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(GameDimens.Gap)) {
                    Box(Modifier.size(104.dp)) {
                        Avatar(state.name)
                        IconButton(avatar,Modifier.align(Alignment.BottomEnd).size(48.dp).background(GameColors.Paper,CircleShape)
                            .border(GameDimens.Border,GameColors.Navy,CircleShape)) {
                            com.tolmol.app.core.ui.NativeIcon(com.tolmol.app.R.drawable.ic_profile_edit,"Edit avatar")
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text(state.name,style=MaterialTheme.typography.headlineSmall)
                        YellowUnderlineLink("Change username",{rename=!rename},enabled=!state.loading)
                    }
                }
                if(rename) TolMolTextField(state.name,{event(EditProfileEvent.Name(it))},Modifier.fillMaxWidth(),
                    enabled=!state.loading,label={Text("Username")},singleLine=true,
                    supportingText={Text("3–24 letters, digits, spaces, underscores or dots")},
                    isError=!state.name.trim().matches(Regex("[A-Za-z0-9 _.]{3,24}")))
            }
            Text("About",style=MaterialTheme.typography.headlineSmall)
            Text("Tell buyers and sellers about yourself and the scrap you deal in.",style=MaterialTheme.typography.bodyMedium,color=GameColors.Muted)
            TolMolTextField(state.bio,{event(EditProfileEvent.Bio(it.take(500)))},Modifier.fillMaxWidth(),enabled=!state.loading,
                label={Text("About you")},minLines=5,maxLines=8,supportingText={Text("${state.bio.length}/500")})
            BrickButton({event(EditProfileEvent.Save)},Modifier.fillMaxWidth(),enabled=state.dirty && state.valid && !state.loading) {
                Text(if(state.loading) "Saving…" else "Save")
            }
            BrickButton(back,Modifier.fillMaxWidth(),enabled=!state.loading,tone=BrickTone.Outline) {Text("Cancel")}
        }
        if(state.error!=null) BrickCard(Modifier.fillMaxWidth()) {
            Text(state.error)
            BrickSecondaryButton({event(if(state.original==null) EditProfileEvent.RetryLoad else EditProfileEvent.Save)},enabled=!state.loading) {Text("Retry")}
        }
        BrickWallFooter(Modifier.fillMaxWidth())
    }
}

private val previewProfile=Profile("preview","sid","", "sid@example.org",com.tolmol.app.feature.auth.domain.Role.entries.toSet(),"2026-11-29T00:00:00Z")
@Preview @Composable private fun ProfileAboutPreview() = TolMolTheme {Column {BrickTopBar("Profile",{});ProfileContent(ProfileUiState(previewProfile,ProfileActivity()),0,{},{},{})}}
@Preview @Composable private fun ProfileActivityPreview() = TolMolTheme {Column {BrickTopBar("Profile",{});ProfileContent(ProfileUiState(previewProfile,ProfileActivity()),1,{},{},{})}}
@Preview @Composable private fun EditProfileEmptyPreview() = TolMolTheme {Column {BrickTopBar("Edit profile",{});EditProfileContent(EditProfileUiState(previewProfile,"sid",""),{},{},{})}}
@Preview @Composable private fun EditProfileChangedPreview() = TolMolTheme {Column {BrickTopBar("Edit profile",{});EditProfileContent(EditProfileUiState(previewProfile,"sid","I deal in paper and metal scrap."),{},{},{})}}
