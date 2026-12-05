package cn.turingzy.ledger.ui.feature.settings.screen

import cn.turingzy.ledger.R
import androidx.compose.ui.res.stringResource
import cn.turingzy.ledger.ui.feature.settings.component.SettingsActionRow
import cn.turingzy.ledger.ui.feature.settings.component.SettingsItemHeight
import cn.turingzy.ledger.ui.feature.settings.component.settingsPageContentPadding
import cn.turingzy.ledger.ui.feature.settings.component.SettingsSubpageScaffold
import cn.turingzy.ledger.ui.feature.settings.component.settingsPageScroll
import cn.turingzy.ledger.ui.component.base.DropdownIndicatorBase
import cn.turingzy.ledger.ui.component.base.KeepActivityWindowStationaryDuringIme
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import cn.turingzy.ledger.navigation.SettingsEditorList
import cn.turingzy.ledger.navigation.SettingsEditorNavHost
import cn.turingzy.ledger.navigation.openSettingsCreatePage
import cn.turingzy.ledger.navigation.settingsCreatePage
import kotlinx.serialization.Serializable
import cn.turingzy.ledger.ui.component.MaterialSymbols
import cn.turingzy.ledger.ui.component.input.LedgerDropdown
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import cn.turingzy.ledger.ui.component.base.CardBase
import cn.turingzy.ledger.ui.component.base.BaseAlertDialog
import cn.turingzy.ledger.ui.component.base.DividerBase
import cn.turingzy.ledger.ui.component.base.IconButtonBase
import cn.turingzy.ledger.ui.component.card.summary.SummaryCardIconButton
import cn.turingzy.ledger.ui.component.card.summary.TopBarIconButton
import androidx.compose.material3.minimumInteractiveComponentSize
import cn.turingzy.ledger.ui.feature.settings.component.SettingsSubpageAddButton
import cn.turingzy.ledger.ui.interaction.uiClickable
import cn.turingzy.ledger.ui.theme.LedgerStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import cn.turingzy.ledger.ui.component.input.FormInputBase
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import cn.turingzy.ledger.model.category.CategoryType
import cn.turingzy.ledger.model.category.CategoryWithIcon
import cn.turingzy.ledger.model.transfer.billImportFallbackCategory
import cn.turingzy.ledger.ui.component.biz.categoryGlyphBiz

/** 账单解析规则的类型别名。 */
internal typealias ParseRulePreview = cn.turingzy.ledger.model.transfer.BillParseRule

/**
 * 获取系统内置预设的账单解析规则列表。
 *
 * @return 预设的解析规则列表
 */
internal fun defaultParseRulePreviews(): List<ParseRulePreview> = ParseRulePreview.defaults()

/**
 * 规则详情页面的导航路由参数。
 *
 * @property id 待查看或编辑的规则唯一 ID
 */
@Serializable
private data class RuleDetail(val id: Long)

/**
 * 默认分类下拉选项。
 *
 * @property id 关联实体的唯一 ID，为 null 表示使用系统兜底分类
 * @property label 显示在界面的文本标签
 */
private data class RuleOption(val id: Long?, val label: String, val icon: ImageVector)

/**
 * 账单解析规则管理页面屏幕组件。
 *
 * 托管规则列表、新建规则及规则详情编辑的二级导航状态流，
 * 协调规则的增删改查。
 *
 * @param categories 现有分类列表，供配置默认分类使用
 * @param rules 现有账单解析规则列表
 * @param onSaveRule 保存或更新解析规则的回调
 * @param onDeleteRule 删除解析规则的回调
 * @param onDismissRequest 退出或返回上一级界面的回调
 */
@Composable
internal fun ParseRulesScreen(
    categories: List<CategoryWithIcon>,
    rules: List<ParseRulePreview>,
    onSaveRule: (ParseRulePreview) -> Unit,
    onDeleteRule: (Long) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val controller = rememberNavController()
    val currentRules by rememberUpdatedState(rules)
    val currentCategories by rememberUpdatedState(categories)
    val saveRule by rememberUpdatedState(onSaveRule)
    val deleteRule by rememberUpdatedState(onDeleteRule)
    val dismiss by rememberUpdatedState(onDismissRequest)
    SettingsEditorNavHost(controller) {
        composable(SettingsEditorList) {
            ParseRuleList(
                rules = currentRules,
                onBack = dismiss,
                onCreate = controller::openSettingsCreatePage,
                onOpenRule = { controller.navigate(RuleDetail(it)) { launchSingleTop = true } },
            )
        }
        composable<RuleDetail> { entry ->
            val id = entry.toRoute<RuleDetail>().id
            val rule = currentRules.firstOrNull { it.id == id }
            var initialRule by remember(entry) { mutableStateOf(rule) }
            LaunchedEffect(rule) {
                if (initialRule == null) initialRule = rule
            }
            val original = initialRule ?: rule
            if (original != null) ParseRuleEditor(
                original, currentCategories, saveRule,
                onClose = { controller.popBackStack() },
                onDelete = {
                    deleteRule(id)
                    controller.popBackStack()
                },
            )
        }
        settingsCreatePage {
            val original = remember {
                ParseRulePreview(id = (currentRules.maxOfOrNull { it.id } ?: 0L) + 1L)
            }
            ParseRuleEditor(original, currentCategories, saveRule, onClose = { controller.popBackStack() })
        }
    }
}

/**
 * 账单解析规则列表展示页面。
 *
 * 罗列所有现存解析规则的名称与起始解析行号，并提供添加新规则的操作入口。
 *
 * @param rules 规则列表
 * @param onBack 返回回调
 * @param onCreate 点击新建规则回调
 * @param onOpenRule 点击查看或编辑指定规则详情的回调
 */
@Composable
private fun ParseRuleList(
    rules: List<ParseRulePreview>,
    onBack: () -> Unit,
    onCreate: () -> Unit,
    onOpenRule: (Long) -> Unit,
) {
    SettingsSubpageScaffold(
        title = stringResource(R.string.ui_import_rules),
        onBack = onBack,
        actions = { SettingsSubpageAddButton(stringResource(R.string.ui_new_import_rule), onCreate) },
    ) {
        LazyColumn(
            Modifier.fillMaxWidth(),
            contentPadding = settingsPageContentPadding(),
            verticalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.inlineGap),
        ) {
            if (rules.isEmpty()) item {
                Text(stringResource(R.string.ui_no_import_rules), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(rules, key = { it.id }) { rule ->
                SettingsActionRow(
                    title = rule.name,
                    subtitle = stringResource(R.string.rule_start_row_summary, rule.startRow),
                    onClick = { onOpenRule(rule.id) },
                )
            }
        }
    }
}

/**
 * 账单解析规则编辑器页面。
 *
 * 用于创建新规则或编辑现有规则。支持配置基础信息（名称、数据起始行）、
 * 列名映射（交易时间、金额、类型、分类、备注）以及按交易类型设置的兜底分类。
 * 编辑现有规则时对有效修改即时自动保存，新建规则时需通过保存按钮提交。
 *
 * @param initialDraft 初始规则草稿数据
 * @param categories 分类列表
 * @param onSaveRule 保存规则回调
 * @param onClose 关闭编辑器回调
 * @param onDelete 删除规则回调，新建规则时为 null
 */
@Composable
internal fun ParseRuleEditor(
    initialDraft: ParseRulePreview,
    categories: List<CategoryWithIcon>,
    onSaveRule: (ParseRulePreview) -> Unit,
    onClose: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val textResources = androidx.compose.ui.platform.LocalContext.current.resources
    var draft by remember { mutableStateOf(initialDraft) }
    var pendingAmountColumn by rememberSaveable { mutableStateOf("") }
    var pendingNoteColumn by rememberSaveable { mutableStateOf("") }
    var showMappingInfo by rememberSaveable { mutableStateOf(false) }
    var showDeleteConfirmation by rememberSaveable { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val colors = MaterialTheme.colorScheme
    val existing = onDelete != null
    KeepActivityWindowStationaryDuringIme()

    fun updateRule(value: ParseRulePreview) {
        if (value == draft) return
        draft = value
        if (existing && value.valid) onSaveRule(value.copy(name = value.name.trim()))
    }

    val ruleToSave = draft.copy(
        amountColumns = pendingAmountColumn.trim().takeIf(String::isNotEmpty)?.let {
            (draft.mappedAmountColumns + it).distinct()
        } ?: draft.amountColumns,
        noteColumns = pendingNoteColumn.trim().takeIf(String::isNotEmpty)?.let {
            (draft.mappedNoteColumns + it).distinct()
        } ?: draft.noteColumns,
    )

    SettingsSubpageScaffold(
        title = stringResource(if (existing) R.string.ui_rule_details else R.string.ui_new_rule),
        modifier = Modifier.testTag("parseRulePage"),
        onBack = {
            if (existing) updateRule(ruleToSave)
            focusManager.clearFocus()
            onClose()
        },
        closeInsteadOfBack = !existing,
        actions = {
            if (existing) {
                TopBarIconButton(
                    imageVector = MaterialSymbols.Delete,
                    contentDescription = stringResource(R.string.ui_delete_rule),
                    onClick = {
                        focusManager.clearFocus()
                        showDeleteConfirmation = true
                    },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                    contentColor = LedgerStyle.colors.destructive,
                )
            } else {
                IconButtonBase(
                    imageVector = MaterialSymbols.Check,
                    contentDescription = stringResource(R.string.ui_save_rule),
                    enabled = ruleToSave.valid,
                    contentColor = colors.tertiary,
                    onClick = {
                        focusManager.clearFocus()
                        onSaveRule(ruleToSave.copy(name = ruleToSave.name.trim()))
                        onClose()
                    },
                )
            }
        },
    ) {
        Column(
            Modifier.fillMaxWidth().settingsPageScroll().testTag("parseRuleForm"),
            verticalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.sectionGap),
        ) {
            Text(textResources.getString(cn.turingzy.ledger.R.string.ui_basic_information), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            RuleFieldGroup {
                RuleTextField(textResources.getString(cn.turingzy.ledger.R.string.ui_rule_name), draft.name, textResources.getString(cn.turingzy.ledger.R.string.ui_enter_a_name), { updateRule(draft.copy(name = it)) })
                RuleDivider()
                RuleTextField(textResources.getString(cn.turingzy.ledger.R.string.ui_starting_row), draft.startRow, textResources.getString(cn.turingzy.ledger.R.string.ui_first_data_row), { updateRule(draft.copy(startRow = it)) }, KeyboardType.Number)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.ui_column_mapping), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                SummaryCardIconButton(
                    imageVector = MaterialSymbols.Info,
                    contentDescription = stringResource(R.string.bill_rule_mapping_info_title),
                    onClick = {
                        focusManager.clearFocus()
                        showMappingInfo = true
                    },
                    modifier = Modifier.size(LedgerStyle.icons.default),
                    containerColor = Color.Transparent,
                    contentColor = LedgerStyle.colors.textSecondary,
                    iconSize = LedgerStyle.icons.small,
                )
            }
            RuleFieldGroup {
                RuleTextField(textResources.getString(cn.turingzy.ledger.R.string.ui_transaction_date), draft.dateColumn, textResources.getString(cn.turingzy.ledger.R.string.ui_e_g_transaction_date), { updateRule(draft.copy(dateColumn = it)) })
                RuleDivider()
                RuleColumnField(
                    label = stringResource(R.string.ui_amount),
                    placeholder = stringResource(R.string.ui_e_g_amount),
                    columns = draft.mappedAmountColumns,
                    input = pendingAmountColumn,
                    onInputChange = { pendingAmountColumn = it },
                    onColumnsChange = { updateRule(draft.copy(amountColumns = it)) },
                )
                RuleDivider()
                RuleTextField(textResources.getString(cn.turingzy.ledger.R.string.ui_transaction_type), draft.typeColumn, textResources.getString(cn.turingzy.ledger.R.string.ui_e_g_transaction_type), { updateRule(draft.copy(typeColumn = it)) })
                RuleDivider()
                RuleTextField(textResources.getString(cn.turingzy.ledger.R.string.ui_category), draft.categoryColumn, textResources.getString(cn.turingzy.ledger.R.string.ui_optional), { updateRule(draft.copy(categoryColumn = it)) })
                RuleDivider()
                RuleColumnField(
                    label = stringResource(R.string.ui_note),
                    placeholder = stringResource(R.string.ui_optional),
                    columns = draft.mappedNoteColumns,
                    input = pendingNoteColumn,
                    onInputChange = { pendingNoteColumn = it },
                    onColumnsChange = { updateRule(draft.copy(noteColumns = it)) },
                )
            }
            Text(stringResource(R.string.ui_default_category), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            RuleFieldGroup {
                listOf(CategoryType.EXPENSE, CategoryType.INCOME).forEachIndexed { index, type ->
                    if (index > 0) RuleDivider()
                    val options = categories.filter { it.category.type == type && !it.category.isDeleted }
                    val fallbackId = billImportFallbackCategory(type, options.map { it.category })?.id
                    val expense = type == CategoryType.EXPENSE
                    val selectedId = if (expense) draft.expenseCategoryId else draft.incomeCategoryId
                    val defaultOption = RuleOption(null, stringResource(R.string.bill_rule_other_category), MaterialSymbols.MoreHoriz)
                    val choices = listOf(defaultOption) + options.filter { it.category.id != fallbackId }.map {
                        RuleOption(it.category.id, it.category.name, it.icon.categoryGlyphBiz())
                    }
                    RuleChoiceDropdown(
                        label = stringResource(if (expense) R.string.ui_expense else R.string.ui_income),
                        selected = choices.firstOrNull { it.id == selectedId } ?: defaultOption,
                        options = choices,
                        onSelect = { option ->
                            updateRule(if (expense) draft.copy(expenseCategoryId = option.id) else draft.copy(incomeCategoryId = option.id))
                        },
                        menuTestTag = if (expense) "ruleExpenseCategoryOptions" else "ruleIncomeCategoryOptions",
                    )
                }
            }
            Text(stringResource(R.string.bill_rule_default_category_hint), style = MaterialTheme.typography.bodySmall, color = LedgerStyle.colors.textSupporting)
        }
    }
    if (showMappingInfo) BaseAlertDialog(
        onDismissRequest = { showMappingInfo = false },
        onConfirm = { showMappingInfo = false },
        confirmLabel = stringResource(R.string.ui_ok),
        showCancel = false,
        title = { Text(stringResource(R.string.bill_rule_mapping_info_title)) },
        text = { Text(stringResource(R.string.bill_rule_mapping_info_body)) },
    )
    if (showDeleteConfirmation && onDelete != null) BaseAlertDialog(
        onDismissRequest = { showDeleteConfirmation = false },
        onConfirm = {
            showDeleteConfirmation = false
            onDelete()
        },
        title = { Text(stringResource(R.string.ui_delete_rule)) },
        text = { Text(stringResource(R.string.bill_rule_delete_confirmation, draft.name.trim().ifEmpty { initialDraft.name })) },
        confirmLabel = stringResource(R.string.bill_delete_action),
        destructive = true,
    )
}

/**
 * 规则表单字段分组卡片容器。
 *
 * @param modifier 修饰符
 * @param content 卡片内承载的字段内容
 */
@Composable
private fun RuleFieldGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    CardBase(modifier, contentPadding = PaddingValues(LedgerStyle.spacing.none), contentSpacing = LedgerStyle.spacing.none, content = content)
}

/**
 * 规则表单字段之间的分割线。
 */
@Composable
private fun RuleDivider() {
    DividerBase(Modifier.padding(horizontal = LedgerStyle.spacing.large))
}

/**
 * 规则表单文本输入行组件。
 *
 * @param label 左侧字段标签
 * @param value 当前输入的文本值
 * @param placeholder 无内容时的占位提示文本
 * @param onChange 文本输入修改时的回调
 * @param keyboardType 弹出的软键盘类型，默认为 [KeyboardType.Text]
 */
@Composable
private fun RuleTextField(
    label: String,
    value: String,
    placeholder: String,
    onChange: (String) -> Unit,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().heightIn(min = SettingsItemHeight).padding(horizontal = LedgerStyle.spacing.large),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            Modifier.width(LedgerStyle.dimensions.formLabelWidth),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurface,
        )
        FormInputBase(
            value = value,
            onValueChange = onChange,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurfaceVariant, textAlign = TextAlign.End),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Done),
            modifier = Modifier.weight(1f).semantics { contentDescription = label },
            decorationBox = { field ->
                androidx.compose.foundation.layout.Box(contentAlignment = Alignment.CenterEnd) {
                    if (value.isEmpty()) Text(placeholder, color = LedgerStyle.colors.textSupporting, style = MaterialTheme.typography.bodyMedium)
                    field()
                }
            },
        )
    }
}

private val columnSeparator = Regex("[\\s\\p{Z}]+")

/** 将空白分隔的表头提交为按顺序排列的可移除标签。 */
@Composable
private fun RuleColumnField(
    label: String,
    placeholder: String,
    columns: List<String>,
    input: String,
    onInputChange: (String) -> Unit,
    onColumnsChange: (List<String>) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current
    var wasFocused by remember { mutableStateOf(false) }

    fun commitInput() {
        if (input.isBlank()) return
        onInputChange("")
        onColumnsChange((columns + input.trim()).distinct())
    }

    Row(
        Modifier.fillMaxWidth().heightIn(min = SettingsItemHeight)
            .padding(horizontal = LedgerStyle.spacing.large, vertical = LedgerStyle.spacing.extraSmall),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            Modifier.width(LedgerStyle.dimensions.formLabelWidth),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurface,
        )
        FlowRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.tiny, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.tiny),
        ) {
            columns.forEach { column ->
                key(column) {
                    Box(
                        Modifier.align(Alignment.CenterVertically)
                            .background(LedgerStyle.colors.fieldBackground, LedgerStyle.shapes.pill),
                    ) {
                        Text(
                            column,
                            Modifier.padding(start = LedgerStyle.spacing.medium, end = 22.dp, top = 5.dp, bottom = 5.dp),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Icon(
                            MaterialSymbols.Close,
                            stringResource(R.string.bill_rule_remove_column, column),
                            Modifier.align(Alignment.CenterEnd).padding(end = 3.dp)
                                .size(16.dp).clip(LedgerStyle.shapes.pill)
                                .uiClickable { onColumnsChange(columns - column) }.padding(2.dp),
                            tint = colors.onSurfaceVariant,
                        )
                    }
                }
            }
            FormInputBase(
                value = input,
                onValueChange = { value ->
                    val parts = value.split(columnSeparator)
                    onInputChange(parts.last())
                    val added = parts.dropLast(1).filter(String::isNotEmpty)
                    if (added.isNotEmpty()) onColumnsChange((columns + added).distinct())
                },
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurfaceVariant, textAlign = TextAlign.End),
                modifier = Modifier.align(Alignment.CenterVertically)
                    .then(
                        when {
                            columns.isEmpty() -> Modifier.fillMaxWidth()
                            input.isEmpty() -> Modifier.width(LedgerStyle.spacing.tiny)
                            else -> Modifier.width(IntrinsicSize.Max)
                        },
                    )
                    .onFocusChanged { state ->
                        if (wasFocused && !state.isFocused) commitInput()
                        wasFocused = state.isFocused
                    }.semantics { contentDescription = label },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    commitInput()
                    focusManager.clearFocus()
                }),
                decorationBox = { field ->
                    Box(contentAlignment = Alignment.CenterEnd) {
                        if (columns.isEmpty() && input.isEmpty()) {
                            Text(
                                placeholder,
                                color = LedgerStyle.colors.textSupporting,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        field()
                    }
                },
            )
        }
    }
}

/**
 * 规则表单下拉选择行组件。
 *
 * @param label 左侧配置标签
 * @param selected 当前选定分类
 * @param options 可选的条目列表
 * @param onSelect 选定某个条目时的回调
 * @param menuTestTag 测试标签
 */
@Composable
private fun RuleChoiceDropdown(
    label: String,
    selected: RuleOption,
    options: List<RuleOption>,
    onSelect: (RuleOption) -> Unit,
    menuTestTag: String,
) {
    val colors = MaterialTheme.colorScheme
    LedgerDropdown(
        options = options,
        optionLabel = { it.label },
        isSelected = { it.id == selected.id },
        onSelect = onSelect,
        menuTestTag = menuTestTag,
        searchPlaceholder = stringResource(R.string.bill_rule_search_categories),
        optionIcon = { option ->
            { Icon(option.icon, null, Modifier.size(LedgerStyle.icons.inline), tint = colors.onSurfaceVariant) }
        },
    ) { anchorModifier, expanded, opensUp, onToggle ->
        Box(
            Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = label }
                .uiClickable(showPressFeedback = false, onClick = onToggle).padding(horizontal = LedgerStyle.spacing.large),
        ) {
            Row(
                anchorModifier.fillMaxWidth().heightIn(min = SettingsItemHeight),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.inlineGap),
            ) {
                Text(
                    label,
                    Modifier.width(LedgerStyle.dimensions.formLabelWidth),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurface,
                )
                Row(
                    Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(LedgerStyle.spacing.extraSmall, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(selected.icon, null, Modifier.size(LedgerStyle.icons.inline), tint = colors.onSurfaceVariant)
                    Text(selected.label, Modifier.weight(1f, fill = false), color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                DropdownIndicatorBase(expanded, opensUp = opensUp)
            }
        }
    }
}
