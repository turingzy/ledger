package cn.turingzy.ledger.model.account

/**
 * 系统内置卡片卡面预设枚举。
 *
 * 定义内置卡面的固定 ID、默认名称和资源 URI。
 *
 * @property id 预设唯一标识（负数，避免与用户自定义 ID 冲突）
 * @property nameZh 预设中文名称
 * @property coverUri 预设封面资源的 URI
 */
internal enum class BuiltInCardFace(
    val id: Long,
    private val nameZh: String,
    private val coverUri: String,
) {
    /**
     * 流光钛金预设（浅色金属质感）。
     */
    IridescentLight(-104L, "流光钛金", "res://card-face/iridescent"),

    /**
     * 深海珠光预设（深色金属质感）。
     */
    PearlDark(-101L, "深海珠光", "res://card-face/deep-sea");

    /**
     * 将当前内置卡面转换为 [CardTemplate] 实例。
     *
     * @param appearance 可选的卡片模板实例，用于覆盖默认名称、自定义封面或状态
     * @return 转换后的 [CardTemplate]
     */
    fun asTemplate(appearance: CardTemplate? = null) = CardTemplate(
        id = id,
        name = appearance?.name?.takeIf { it.isNotBlank() } ?: nameZh,
        coverUri = appearance?.coverUri?.takeIf { it.isNotBlank() && !it.startsWith("res://") } ?: coverUri,
        textColor = appearance?.textColor ?: "#FFFFFF",
        isSystem = true,
        isDeleted = appearance?.isDeleted ?: false,
    )

    /**
     * 检查给定的卡片模板是否使用了当前预设的默认名称。
     *
     * @param template 待检查的卡片模板
     * @return true 表示使用了默认名称
     */
    fun hasDefaultName(template: CardTemplate): Boolean = template.name == nameZh

    companion object {
        /**
         * 根据预设 ID 查找对应的内置卡面枚举项。
         *
         * @param id 预设 ID
         * @return 匹配的 [BuiltInCardFace]，未找到则返回 null
         */
        fun byId(id: Long?): BuiltInCardFace? = entries.firstOrNull { it.id == id }

        /**
         * 根据固定 ID 匹配有效的内置卡面预设。
         *
         * @param template 卡片模板
         * @return 匹配的 [BuiltInCardFace]，若非系统模板或已删除则返回 null
         */
        fun forTemplate(template: CardTemplate): BuiltInCardFace? =
            if (template.isSystem && !template.isDeleted) byId(template.id) else null
    }
}

/** 未指定卡面时，使用当前保存的默认内置外观。 */
internal fun CardTemplate?.resolveBuiltInAppearance(templates: List<CardTemplate>): CardTemplate? =
    this ?: templates.firstOrNull { it.id == BuiltInCardFace.IridescentLight.id && !it.isDeleted }
