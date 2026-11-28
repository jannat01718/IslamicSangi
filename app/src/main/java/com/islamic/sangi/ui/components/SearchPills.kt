package com.islamic.sangi.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islamic.sangi.ui.icons.AppIcons
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.cssText

/**
 * `.qs-bar` (the gold search pill of the Names, Dua ... pages): 1px gold border (.75), 3 / 3 / 3 / 18 padding, 8 gap,
 * shadow 0 2 6; input 16sp; the round gold button is 34. Focus-within: --gold-soft border and a 3px halo.
 * The box keeps its own text, so the cursor never jumps; [value] is only followed when it changes elsewhere.
 */
@Composable
fun GoldSearchBar(
    value: String,
    hint: String,
    description: String,
    onValue: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** Pages that search on Enter / on the gold button (Mosque); null = the Names / Quran behaviour (search as you type). */
    onSearch: (() -> Unit)? = null,
) {
    val c = AppTheme.colors
    val pill = RoundedCornerShape(999.dp)
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var focused by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf(value) }
    LaunchedEffect(value) { if (text != value) text = value }
    Row(
        modifier
            .fillMaxWidth()
            .shadow(2.dp, pill, ambientColor = Color(0x1F042819), spotColor = Color(0x1F042819))
            .drawBehind {
                if (focused) {
                    val w = 3.dp.toPx()
                    drawRoundRect(
                        Color(0x40F0C64E), Offset(-w / 2, -w / 2),
                        androidx.compose.ui.geometry.Size(size.width + w, size.height + w),
                        CornerRadius(size.height / 2 + w / 2), Stroke(w),
                    )
                }
            }
            .border(1.dp, if (focused) c.goldSoft else Color(0xBFF0C64E), pill)
            .padding(start = 18.dp, top = 3.dp, end = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.weight(1f)) {
            if (text.isEmpty()) {
                Text(hint, style = cssText(16.sp, 400, 1.75f), color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            BasicTextField(
                value = text,
                onValueChange = { text = it; onValue(it) },
                singleLine = true,
                textStyle = cssText(16.sp, 400, 1.75f).copy(color = c.ink),
                cursorBrush = SolidColor(c.ink),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus(); onSearch?.invoke() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus)
                    .onFocusChanged { focused = it.isFocused }
                    .semantics { contentDescription = description },
            )
        }
        Box(
            Modifier
                .size(34.dp)
                .shadow(3.dp, CircleShape)
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(c.goldSoft, Color(0xFFE3B23C))))
                // HTML: the button only focuses the box (a text in it is already searched)
                .clickable(role = Role.Button) {
                    if (onSearch != null) { focusManager.clearFocus(); onSearch() } else { focus.requestFocus(); keyboard?.show() }
                }
                .semantics { contentDescription = description },
            contentAlignment = Alignment.Center,
        ) {
            Icon(AppIcons.Find, null, Modifier.size(17.dp), tint = Color(0xFF3B2A06))
        }
    }
}

/** `.pill`: 40 high, pill shape, 1px --line border, padding 8 14, 16sp; `.pill.on` / `.pill.active` white on --g. */
@Composable
fun FilterPill(label: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier
            .height(40.dp)
            .clip(shape)
            .background(if (on) c.g else Color.Transparent)
            .border(BorderStroke(1.dp, if (on) c.g else c.line), shape)
            .clickable(role = Role.Button, interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .semantics { selected = on }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = cssText(16.sp, 400, 1.2f), color = if (on) Color.White else c.ink, maxLines = 1, softWrap = false)
    }
}
