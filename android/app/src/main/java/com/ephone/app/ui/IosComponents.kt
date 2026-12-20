package com.ephone.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

fun Modifier.tap(onClick: () -> Unit): Modifier = composed {
    clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onClick,
    )
}

@Composable
fun T(
    text: String,
    modifier: Modifier = Modifier,
    size: Int = 17,
    color: Color = Ios.c.label,
    weight: FontWeight = FontWeight.Normal,
    align: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = size.sp,
        fontWeight = weight,
        textAlign = align,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun Sep() {
    Box(Modifier.fillMaxWidth().height(0.5.dp).background(Ios.c.separator))
}

@Composable
fun IosTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(Ios.c.bg)
            .statusBarsPadding()
            .height(44.dp),
    ) {
        if (onBack != null) {
            Row(
                Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .tap(onBack)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                T("‹", size = 34, color = Ios.c.blue)
                T("返回", color = Ios.c.blue)
            }
        }
        T(title, Modifier.align(Alignment.Center), weight = FontWeight.SemiBold)
        Row(
            Modifier.align(Alignment.CenterEnd).padding(end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = trailing,
        )
    }
}

@Composable
fun IosTextButton(text: String, color: Color = Ios.c.blue, onClick: () -> Unit) {
    Box(Modifier.height(44.dp).tap(onClick).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
        T(text, color = color)
    }
}

@Composable
fun IosButton(text: String, color: Color = Ios.c.blue, filled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (filled) color else Ios.c.card)
            .tap(onClick),
        contentAlignment = Alignment.Center,
    ) {
        T(text, color = if (filled) Color.White else color, weight = FontWeight.SemiBold)
    }
}

@Composable
fun IosGroup(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Ios.c.card)) {
        content()
    }
}

@Composable
fun IosRow(title: String, value: String? = null, color: Color = Ios.c.label, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(48.dp).tap(onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        T(title, Modifier.weight(1f), color = color)
        if (value != null) T(value, color = Ios.c.secondary)
        T("  ›", color = Ios.c.separator)
    }
}

@Composable
fun IosField(
    title: String,
    value: String,
    onChange: (String) -> Unit,
    minLines: Int = 1,
    secret: Boolean = false,
) {
    Column(Modifier.fillMaxWidth()) {
        T(title, Modifier.padding(start = 16.dp, bottom = 6.dp), size = 13, color = Ios.c.secondary)
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Ios.c.card)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            BasicTextField(
                value = value,
                onValueChange = onChange,
                textStyle = TextStyle(color = Ios.c.label, fontSize = 17.sp),
                cursorBrush = SolidColor(Ios.c.blue),
                minLines = minLines,
                visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun IosDialog(
    title: String,
    message: String? = null,
    confirmText: String,
    onConfirm: () -> Unit,
    dismissText: String? = null,
    onDismiss: () -> Unit = {},
    destructive: Boolean = false,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .width(270.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Ios.c.card),
        ) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                T(title, weight = FontWeight.SemiBold, align = TextAlign.Center)
                if (!message.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    T(message, size = 13, align = TextAlign.Center)
                }
            }
            Sep()
            Row(Modifier.fillMaxWidth().height(44.dp)) {
                if (dismissText != null) {
                    Box(Modifier.weight(1f).fillMaxHeight().tap(onDismiss), contentAlignment = Alignment.Center) {
                        T(dismissText, color = Ios.c.blue)
                    }
                    Box(Modifier.width(0.5.dp).fillMaxHeight().background(Ios.c.separator))
                }
                Box(Modifier.weight(1f).fillMaxHeight().tap(onConfirm), contentAlignment = Alignment.Center) {
                    T(
                        confirmText,
                        color = if (destructive) Ios.c.red else Ios.c.blue,
                        weight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
fun IosLoading(text: String) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    ) {
        Column(
            Modifier.clip(RoundedCornerShape(14.dp)).background(Ios.c.card).padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            CircularProgressIndicator(color = Ios.c.blue)
            T(text, size = 15)
        }
    }
}

@Composable
fun IosActionSheet(
    title: String? = null,
    actions: List<Pair<String, () -> Unit>>,
    onDismiss: () -> Unit,
    destructiveIndex: Int = -1,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onDismiss() } },
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
                    .navigationBarsPadding()
                    .pointerInput(Unit) { detectTapGestures { } },
            ) {
                Column(Modifier.clip(RoundedCornerShape(14.dp)).background(Ios.c.card)) {
                    if (title != null) {
                        T(
                            title,
                            Modifier.fillMaxWidth().padding(14.dp),
                            size = 13,
                            color = Ios.c.secondary,
                            align = TextAlign.Center,
                        )
                        Sep()
                    }
                    actions.forEachIndexed { i, (text, fn) ->
                        Box(
                            Modifier.fillMaxWidth().height(56.dp).tap { onDismiss(); fn() },
                            contentAlignment = Alignment.Center,
                        ) {
                            T(text, size = 20, color = if (i == destructiveIndex) Ios.c.red else Ios.c.blue)
                        }
                        if (i < actions.lastIndex) Sep()
                    }
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Ios.c.card)
                        .tap(onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    T("取消", size = 20, color = Ios.c.blue, weight = FontWeight.SemiBold)
                }
            }
        }
    }
}
