package cn.turingzy.ledger.ui.feature.wallet.sheet

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import cn.turingzy.ledger.R
import cn.turingzy.ledger.ui.component.MaterialSymbols
import cn.turingzy.ledger.ui.component.base.IconButtonBase
import cn.turingzy.ledger.ui.feature.settings.screen.NewCardTemplatePage
import kotlinx.coroutines.launch
import cn.turingzy.ledger.ui.theme.LedgerStyle
import cn.turingzy.ledger.ui.component.base.SurfaceBase
import cn.turingzy.ledger.ui.component.base.DialogWindowBase
import cn.turingzy.ledger.ui.component.base.DialogActions
import cn.turingzy.ledger.ui.component.base.dialogContentPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.turingzy.ledger.model.account.CardTemplate
import cn.turingzy.ledger.model.account.BuiltInCardFace
import cn.turingzy.ledger.ui.component.card.bank.BankCardAspectRatio
import cn.turingzy.ledger.ui.component.card.bank.rememberCircularCardPagerState
import cn.turingzy.ledger.ui.component.card.bank.CardPageIndicator
import cn.turingzy.ledger.ui.component.card.bank.TitaniumBankCard
import cn.turingzy.ledger.ui.component.card.bank.titaniumTitle

/**
 * 账户卡面设计选择弹窗。
 *
 * 允许用户通过左右滑动预览并挑选内置或自定义的银行卡卡面样式。
 *
 * @param templates 可用的卡面模板列表
 * @param selectedId 当前已选中的模板 ID
 * @param onDismiss 关闭弹窗回调
 * @param onConfirm 确认选择卡面回调，传回所选模板 ID
 * @param onCreate 保存新卡面并返回模板 ID，提供时显示新增入口
 */
@Composable
internal fun AccountCardFaceDialog(
    templates: List<CardTemplate>,
    selectedId: Long?,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit,
    onCreate: (suspend (CardTemplate) -> Long?)? = null,
) {
    val textResources = androidx.compose.ui.platform.LocalResources.current
    val faces = remember(templates) { templates.filterNot { it.isDeleted } }

    var activeId by rememberSaveable(selectedId) {
        mutableLongStateOf(selectedId ?: BuiltInCardFace.IridescentLight.id)
    }
    var creating by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val faceNames = faces.map { it.titaniumTitle() }
    val nameStyle = MaterialTheme.typography.bodySmall
    val nameMeasurer = rememberTextMeasurer()
    // 卡面名称可能使用不同的备用字体，统一保留所有名称所需的单行高度。
    val nameHeight = remember(faceNames, nameStyle, nameMeasurer) {
        faceNames.maxOfOrNull { nameMeasurer.measure(it, nameStyle, maxLines = 1, softWrap = false).size.height } ?: 0
    }
    DialogWindowBase(onDismissRequest = { if (!creating) onDismiss() }, centerInWindow = true) {
        SurfaceBase(
            shape = LedgerStyle.shapes.dialog,
            color = LedgerStyle.colors.overlay, contentColor = LedgerStyle.colors.textPrimary,
        ) {
            Column(Modifier.dialogContentPadding(LedgerStyle.spacing.extraLarge), verticalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.large)) {
                val pager = if (faces.isEmpty()) null else key(activeId) {
                    rememberCircularCardPagerState(faces.map { it.id }, activeId)
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.ui_select_card_design), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    if (onCreate != null) {
                        IconButtonBase(
                            MaterialSymbols.Add, stringResource(R.string.ui_new_card_design),
                            onClick = { creating = true },
                        )
                    }
                }
                if (pager == null) {
                    Text(textResources.getString(R.string.ui_no_cards), style = LedgerStyle.typography.bodyMedium)
                    DialogActions(onCancel = null, onConfirm = onDismiss, confirmLabel = textResources.getString(R.string.ui_cancel))
                    return@Column
                }
                HorizontalPager(
                    state = pager,
                    modifier = Modifier.fillMaxWidth().aspectRatio(BankCardAspectRatio).testTag("accountCardFacePager"),
                    key = { it },
                    pageSpacing = 12.dp,
                ) { page ->
                    val face = faces[Math.floorMod(page, faces.size)]
                    TitaniumBankCard(
                        template = face,
                        modifier = Modifier.fillMaxWidth(),
                        motionEnabled = page == pager.settledPage,
                    )
                }
                CardPageIndicator(faces.size, Math.floorMod(pager.currentPage, faces.size))
                Box(Modifier.fillMaxWidth().height(with(LocalDensity.current) { nameHeight.toDp() }), contentAlignment = Alignment.Center) {
                    Text(
                        faceNames[Math.floorMod(pager.currentPage, faces.size)],
                        style = nameStyle, color = colors.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                DialogActions(
                    onCancel = onDismiss,
                    onConfirm = { onConfirm(faces[Math.floorMod(pager.settledPage, faces.size)].id) },
                    confirmLabel = textResources.getString(cn.turingzy.ledger.R.string.ui_apply_card_design),
                    confirmEnabled = !pager.isScrollInProgress,
                )
            }
        }
    }

    // 新增页覆盖选择器，关闭时沿用原来的窗口和轮播位置。
    if (creating && onCreate != null) {
        CreateAccountCardFace(
            onCreate = onCreate,
            onClose = { creating = false },
            onCreated = {
                activeId = it
                creating = false
            },
        )
    }
}

/** 从账户选择器打开卡面管理使用的新增表单，保存后回到卡面轮播。 */
@Composable
private fun CreateAccountCardFace(
    onCreate: suspend (CardTemplate) -> Long?,
    onClose: () -> Unit,
    onCreated: (Long) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var coverUri by rememberSaveable { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var saveFailed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            coverUri = uri.toString()
            saveFailed = false
        }
    }
    DialogWindowBase(
        onDismissRequest = { if (!saving) onClose() },
        fullScreen = true,
    ) {
        SurfaceBase(Modifier.fillMaxSize().imePadding(), color = LedgerStyle.colors.background) {
            NewCardTemplatePage(
                pending = CardTemplate(name = name, coverUri = coverUri),
                onChange = { name = it.name },
                onChooseImage = {
                    if (!saving) picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onClose = { if (!saving) onClose() },
                onSave = {
                    if (!saving) {
                        val draft = CardTemplate(name = name.trim(), coverUri = coverUri)
                        saving = true
                        saveFailed = false
                        scope.launch {
                            try {
                                val id = onCreate(draft)
                                if (id == null) saveFailed = true else onCreated(id)
                            } finally {
                                saving = false
                            }
                        }
                    }
                },
                saving = saving,
                saveFailed = saveFailed,
            )
        }
    }
}
