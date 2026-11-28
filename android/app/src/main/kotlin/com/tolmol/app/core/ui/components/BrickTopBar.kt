package com.tolmol.app.core.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.unit.dp
import com.tolmol.app.R
import com.tolmol.app.core.ui.NativeIcon
import com.tolmol.app.core.ui.theme.*

class BackNavigation(val pop: () -> Unit) {
    var intercept: (() -> Unit)? = null
    fun back() { intercept?.invoke() ?: pop() }
}
val LocalPushedScreen = staticCompositionLocalOf { false }
val LocalBackNavigation = staticCompositionLocalOf<BackNavigation?> { null }

@Composable
fun BrickTopBar(title: String,back: () -> Unit,titleContent:(@Composable ()->Unit)?=null,actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().heightIn(min=GameDimens.Toolbar).padding(horizontal=GameDimens.SmallGap),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(GameDimens.SmallGap)) {
        IconButton(back,Modifier.size(48.dp).border(GameDimens.Border,GameColors.Navy,CircleShape)) {NativeIcon(R.drawable.ic_ui_back,"Back")}
        if(titleContent==null) Text(title,Modifier.weight(1f),style=MaterialTheme.typography.headlineSmall,color=GameColors.Navy)
        else Box(Modifier.weight(1f)) {titleContent()}
        actions()
    }
}
