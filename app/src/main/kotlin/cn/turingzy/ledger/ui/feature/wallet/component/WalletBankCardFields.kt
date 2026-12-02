package cn.turingzy.ledger.ui.feature.wallet.component

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.os.PersistableBundle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.unit.Constraints
import androidx.lifecycle.compose.LifecycleResumeEffect
import cn.turingzy.ledger.R
import cn.turingzy.ledger.model.account.Account
import cn.turingzy.ledger.ui.component.MaterialSymbols
import cn.turingzy.ledger.ui.component.base.FormFieldFrameBase
import cn.turingzy.ledger.ui.component.card.summary.TopBarIconButton
import cn.turingzy.ledger.ui.component.input.DropdownDirection
import cn.turingzy.ledger.ui.component.input.FormInputBase
import cn.turingzy.ledger.ui.feature.wallet.sheet.AccountExpiryField
import cn.turingzy.ledger.ui.feature.wallet.sheet.AccountFormInput
import cn.turingzy.ledger.ui.feature.wallet.sheet.AccountTotalAssetsField
import cn.turingzy.ledger.ui.interaction.rememberUiAction
import cn.turingzy.ledger.ui.theme.LedgerStyle
import kotlinx.coroutines.delay

/** 卡号占整行，有效期和计入总资产共用添加账户的表单控件。 */
@Composable
internal fun BankCardFields(account: Account, input: AccountFormInput, onChange: (AccountFormInput) -> Unit) {
    CardNumberField(
        account.id, input.normalizedCardNumber.orEmpty(),
        onChange = { onChange(input.copy(cardNumber = it.filter { char -> char in '0'..'9' }.take(19))) },
        error = stringResource(R.string.wallet_invalid_detail_card_number).takeUnless { input.cardNumberValidForDetails(account) },
    )
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val spacing = LedgerStyle.spacing
        val typography = LedgerStyle.typography.cardTitle
        val measurer = rememberTextMeasurer()
        val widestLabel = maxOf(
            measurer.measure(stringResource(R.string.wallet_card_expiry), style = typography).size.width,
            measurer.measure(stringResource(R.string.ui_include_in_total_assets), style = typography).size.width,
        )
        val fieldMinWidth = with(LocalDensity.current) { widestLabel.toDp() } + spacing.medium
        FlowRow(
            Modifier.fillMaxWidth(),
            maxItemsInEachRow = if (maxWidth >= fieldMinWidth * 2 + spacing.medium) 2 else 1,
            horizontalArrangement = Arrangement.spacedBy(spacing.medium),
            verticalArrangement = Arrangement.spacedBy(spacing.medium),
        ) {
            AccountExpiryField(
                value = input.cardExpiry, onChange = { onChange(input.copy(cardExpiry = it)) },
                isError = !input.expiryValid, modifier = Modifier.weight(1f), underlined = true,
            )
            AccountTotalAssetsField(
                included = input.includeInTotal, onSelect = { onChange(input.copy(includeInTotal = it)) },
                modifier = Modifier.weight(1f), direction = DropdownDirection.UP, underlined = true,
            )
        }
    }
}

/** 点击卡号进入明文编辑，失焦后恢复遮蔽，复制操作仅在编辑时显示。 */
@Composable
private fun CardNumberField(accountId: Long, value: String, onChange: (String) -> Unit, error: String?) {
    var editing by remember(accountId) { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val label = stringResource(R.string.wallet_card_number)
    val typography = LedgerStyle.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
    val colors = LedgerStyle.colors
    LifecycleResumeEffect(accountId) {
        onPauseOrDispose { editing = false }
    }
    FormFieldFrameBase(
        label, focused = editing, error = error, onClick = { editing = true },
        underlined = true,
    ) {
        val canCopy = error == null && value.length > 4
        val fullNumber = formatCardNumberForDisplay(value).ifEmpty { "—" }
        val maskedNumber = formatCardNumberForDisplay(value, masked = true).ifEmpty { "—" }
        BoxWithConstraints(Modifier.weight(1f)) {
            val measurer = rememberTextMeasurer()
            val valueConstraints = Constraints(maxWidth = constraints.maxWidth)
            val maskSize = typography.fontSize * 1.5f
            val digitWidth = measurer.measure("0", typography).getBoundingBox(0).width
            val maskWidth = measurer.measure("*", typography.copy(fontSize = maskSize)).getBoundingBox(0).width
            val maskedText = remember(maskedNumber, maskSize, digitWidth, maskWidth) {
                buildAnnotatedString {
                    append(maskedNumber)
                    val maskStyle = SpanStyle(
                        fontSize = maskSize,
                        // 放大后的星号下移，使字形中心与数字对齐。
                        baselineShift = BaselineShift(-0.40f),
                        textGeometricTransform = TextGeometricTransform(scaleX = digitWidth / maskWidth),
                    )
                    maskedNumber.forEachIndexed { index, char ->
                        if (char == '*') addStyle(maskStyle, index, index + 1)
                    }
                }
            }
            val fullLayout = measurer.measure(fullNumber, typography, constraints = valueConstraints)
            val maskedLayout = measurer.measure(maskedText, typography, constraints = valueConstraints)
            // 两种状态共用基线和占位高度，只用同宽的放大星号替换被遮蔽数字。
            val baseline = maxOf(fullLayout.firstBaseline, maskedLayout.firstBaseline)
            val descent = maxOf(fullLayout.size.height - fullLayout.firstBaseline, maskedLayout.size.height - maskedLayout.firstBaseline)
            val valueHeight = with(LocalDensity.current) { (baseline + descent).toDp() }
            val baselineInset = with(LocalDensity.current) { (baseline - maskedLayout.firstBaseline).toDp() }
            Box(
                Modifier.heightIn(min = valueHeight),
                contentAlignment = if (editing) Alignment.CenterStart else Alignment.TopStart,
            ) {
                if (editing) {
                    val requester = remember { FocusRequester() }
                    var receivedFocus by remember { mutableStateOf(false) }
                    FormInputBase(
                        value = value, onValueChange = onChange, isError = error != null,
                        textStyle = typography,
                        modifier = Modifier.fillMaxWidth().focusRequester(requester).onFocusChanged {
                            if (it.isFocused) receivedFocus = true
                            else if (receivedFocus) editing = false
                        }.semantics { contentDescription = label },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                        visualTransformation = GroupedCardNumber,
                        decorationBox = { inner ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (value.isEmpty()) Text("—", style = typography, color = colors.textSupporting)
                                inner()
                            }
                        },
                    )
                    LaunchedEffect(requester) { requester.requestFocus() }
                } else {
                    Text(
                        maskedText,
                        modifier = Modifier.padding(top = baselineInset),
                        style = typography,
                        color = when {
                            error != null -> colors.destructive
                            value.isEmpty() -> colors.textSupporting
                            else -> colors.textPrimary
                        },
                    )
                }
            }
        }
        if (canCopy) {
            Box(Modifier.size(LedgerStyle.dimensions.compactIconButton), contentAlignment = Alignment.Center) {
                if (editing) CopyCardNumberButton(label, value)
            }
        }
    }
}

/** 复制原始卡号后短暂显示绿色勾选反馈，剪贴板内容标记为敏感。 */
@Composable
private fun CopyCardNumberButton(label: String, number: String) {
    val context = LocalContext.current
    var copied by remember(number) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(2000)
            copied = false
        }
    }
    if (copied) {
        Icon(
            imageVector = MaterialSymbols.Check,
            contentDescription = stringResource(R.string.wallet_field_copied),
            modifier = Modifier.size(LedgerStyle.icons.small).semantics { liveRegion = LiveRegionMode.Polite },
            tint = MaterialTheme.colorScheme.tertiary,
        )
    } else {
        TopBarIconButton(
            imageVector = MaterialSymbols.FileCopy,
            contentDescription = stringResource(R.string.wallet_copy_card_field, label),
            onClick = rememberUiAction(onAction = copy@{
                val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return@copy
                val clip = ClipData.newPlainText(label, number)
                clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
                clipboard.setPrimaryClip(clip)
                copied = true
            }),
            iconSize = LedgerStyle.icons.inline,
        )
    }
}

/** 明文和遮蔽状态使用相同分组，并始终将末四位单独展示。 */
internal fun formatCardNumberForDisplay(number: String, masked: Boolean = false): String {
    if (number.length <= 4) return number
    val prefix = if (masked) "*".repeat(number.length - 4) else number.dropLast(4)
    return "${prefix.chunked(4).joinToString(" ")} ${number.takeLast(4)}"
}

/** 编辑时沿用显示分组，分隔空格两侧的光标对应同一个数字边界。 */
internal val GroupedCardNumber = VisualTransformation { digits ->
    val grouped = formatCardNumberForDisplay(digits.text)
    val originalPositions = IntArray(digits.length + 1)
    val displayedPositions = IntArray(grouped.length + 1)
    var originalOffset = 0
    grouped.forEachIndexed { offset, char ->
        if (char != ' ') {
            originalPositions[originalOffset] = offset
            originalOffset++
        }
        displayedPositions[offset + 1] = originalOffset
    }
    originalPositions[originalOffset] = grouped.length
    TransformedText(AnnotatedString(grouped), object : OffsetMapping {
        override fun originalToTransformed(offset: Int): Int = originalPositions[offset]
        override fun transformedToOriginal(offset: Int): Int = displayedPositions[offset]
    })
}

