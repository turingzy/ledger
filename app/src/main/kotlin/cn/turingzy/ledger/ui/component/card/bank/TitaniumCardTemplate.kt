package cn.turingzy.ledger.ui.component.card.bank

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import cn.turingzy.ledger.R
import cn.turingzy.ledger.model.account.CardTemplate
import cn.turingzy.ledger.model.account.BuiltInCardFace
import cn.turingzy.ledger.ui.theme.TitaniumPreset

/**
 * 根据卡片模板 [CardTemplate] 获取对应的钛金属材质预设 [TitaniumPreset]。
 *
 * 若为内置卡面则返回对应的预设材质；若为自定义模板或 `null`，默认返回 [TitaniumPreset.IridescentLight]。
 */
internal fun CardTemplate?.titaniumPreset(): TitaniumPreset = when (this?.let(BuiltInCardFace::forTemplate)) {
    BuiltInCardFace.PearlDark -> TitaniumPreset.PearlDark
    BuiltInCardFace.IridescentLight, null -> TitaniumPreset.IridescentLight
}

/**
 * 获取卡片模板的展示标题。
 *
 * 若为默认命名的内置卡面，则返回对应的多语言本地化名称；否则返回用户自定义模板名称。
 */
@Composable
internal fun CardTemplate?.titaniumTitle(): String {
    val face = if (this == null) BuiltInCardFace.IridescentLight else BuiltInCardFace.forTemplate(this)
        ?.takeIf { it.hasDefaultName(this) }
    return when (face) {
        BuiltInCardFace.IridescentLight -> stringResource(R.string.ui_card_iridescent)
        BuiltInCardFace.PearlDark -> stringResource(R.string.ui_card_pearl_dark)
        null -> requireNotNull(this).name
    }
}

/**
 * 解析卡片模板的封面背景图片 [Uri]。
 *
 * 仅当模板未被删除且协议为 "content"、"file" 或 "android.resource" 时有效。
 */
@Composable
internal fun CardTemplate?.titaniumImageUri(): Uri? = remember(this?.coverUri, this?.isDeleted) {
    this?.takeUnless { it.isDeleted }?.coverUri?.let(Uri::parse)
        ?.takeIf { it.scheme in setOf("content", "file", "android.resource") }
}
