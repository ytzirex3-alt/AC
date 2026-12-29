package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ButtonIcon

@DrawableRes
fun buttonIconDrawableRes(icon: ButtonIcon): Int? = when (icon) {
    ButtonIcon.SWORD -> R.drawable.ic_btn_sword
    ButtonIcon.PLUS -> R.drawable.ic_btn_plus
    ButtonIcon.BOLT -> R.drawable.ic_btn_bolt
    ButtonIcon.SHIELD -> R.drawable.ic_btn_shield
    ButtonIcon.PICKAXE -> R.drawable.ic_btn_pickaxe
    ButtonIcon.TARGET -> R.drawable.ic_btn_target
    ButtonIcon.STAR -> R.drawable.ic_btn_star
    ButtonIcon.HEART -> R.drawable.ic_btn_heart
    ButtonIcon.FLAME -> R.drawable.ic_btn_flame
    ButtonIcon.CROWN -> R.drawable.ic_btn_crown
    ButtonIcon.DIAMOND -> R.drawable.ic_btn_diamond
    ButtonIcon.SKULL -> R.drawable.ic_btn_skull
    ButtonIcon.NONE -> null
}

@StringRes
fun buttonIconLabelRes(icon: ButtonIcon): Int = when (icon) {
    ButtonIcon.SWORD -> R.string.icon_sword
    ButtonIcon.PLUS -> R.string.icon_plus
    ButtonIcon.BOLT -> R.string.icon_bolt
    ButtonIcon.SHIELD -> R.string.icon_shield
    ButtonIcon.PICKAXE -> R.string.icon_pickaxe
    ButtonIcon.TARGET -> R.string.icon_target
    ButtonIcon.STAR -> R.string.icon_star
    ButtonIcon.HEART -> R.string.icon_heart
    ButtonIcon.FLAME -> R.string.icon_flame
    ButtonIcon.CROWN -> R.string.icon_crown
    ButtonIcon.DIAMOND -> R.string.icon_diamond
    ButtonIcon.SKULL -> R.string.icon_skull
    ButtonIcon.NONE -> R.string.icon_text
}

@Composable
fun ButtonGlyph(
    icon: ButtonIcon,
    fallbackLabel: String,
    tint: Color,
    iconModifier: Modifier = Modifier,
    textSize: TextUnit = 15.sp,
    isActiveTyping: Boolean = false
) {
    val res = buttonIconDrawableRes(icon)
    when {
        isActiveTyping -> Text(
            text = "⚡",
            color = tint,
            fontWeight = FontWeight.Bold,
            fontSize = textSize
        )
        res != null -> Icon(
            painter = painterResource(id = res),
            contentDescription = stringResource(buttonIconLabelRes(icon)),
            tint = tint,
            modifier = iconModifier
        )
        else -> Text(
            text = fallbackLabel,
            color = tint,
            fontWeight = FontWeight.Bold,
            fontSize = textSize
        )
    }
}
