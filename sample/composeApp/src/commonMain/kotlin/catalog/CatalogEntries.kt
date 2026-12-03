package io.tedd.cmp.hig.sample.catalog

/** HIG 분류순 카탈로그 섹션(설계 §4). */
enum class CatalogCategory(val title: String) {
    Foundation("Foundation"),
    Actions("Menus and actions"),
    Selection("Selection and input"),
    Presentation("Presentation"),
    Navigation("Navigation and search"),
    Lists("Lists and tables"),
    Status("Status"),
}

/**
 * 목록 한 줄 = 카탈로그 페이지 하나. [id]·[name] 은 대표 컴포넌트, [aliases] 는 같은 페이지에서 함께 보여 주는
 * 나머지 컴포넌트(ID 와 이름). 설계 §4 의 52개 ID 는 대표와 [aliases] 를 합쳐 모두 남는다.
 */
data class CatalogEntry(
    val id: String,
    val name: String,
    val category: CatalogCategory,
    val aliases: List<Pair<String, String>> = emptyList(),
) {
    /** [query] 가 대표·동반 컴포넌트의 이름이나 ID, 분류 이름과 맞는지 여부. */
    fun matches(query: String): Boolean =
        query.isEmpty() || category.title.contains(query, true) ||
            (listOf(id to name) + aliases).any { (i, n) -> n.contains(query, true) || i.equals(query, true) }

    /** [componentId] 가 대표이거나 동반 컴포넌트인지 여부. */
    fun covers(componentId: String): Boolean = id == componentId || aliases.any { it.first == componentId }
}

private fun entry(category: CatalogCategory, main: Pair<String, String>, vararg aliases: Pair<String, String>) =
    CatalogEntry(main.first, main.second, category, aliases.toList())

/** 페이지 단위 목록. 같은 페이지를 여는 컴포넌트는 한 줄로 묶는다. */
val CatalogEntries: List<CatalogEntry> = listOf(
    entry(CatalogCategory.Foundation, "F1" to "HigText"),
    entry(CatalogCategory.Foundation, "F2" to "HigIcon"),
    entry(CatalogCategory.Foundation, "F3" to "HigLabel"),
    entry(CatalogCategory.Foundation, "F4" to "HigDivider"),
    entry(CatalogCategory.Foundation, "F5" to "HigGlassContainer"),
    entry(CatalogCategory.Actions, "A1" to "HigButton", "A2" to "HigIconButton", "A3" to "HigFloatingButton", "A6" to "HigBackButton"),
    entry(CatalogCategory.Actions, "A4" to "HigPullDownButton", "A5" to "HigPopUpButton", "P1" to "HigMenu", "P2" to "HigContextMenu"),
    entry(CatalogCategory.Selection, "S1" to "HigToggle"),
    entry(CatalogCategory.Selection, "S2" to "HigCheckbox", "S3" to "HigRadioGroup"),
    entry(CatalogCategory.Selection, "S4" to "HigSlider", "S5" to "HigRangeSlider"),
    entry(CatalogCategory.Selection, "S6" to "HigStepper"),
    entry(CatalogCategory.Selection, "S7" to "HigSegmentedControl"),
    entry(CatalogCategory.Selection, "S8" to "HigPageControl"),
    entry(CatalogCategory.Selection, "S9" to "HigTextField", "S10" to "HigSecureField", "S12" to "HigTextEditor"),
    entry(CatalogCategory.Selection, "S11" to "HigSearchField"),
    entry(CatalogCategory.Selection, "S13" to "HigWheelPicker"),
    entry(CatalogCategory.Selection, "S14" to "HigDatePicker", "S15" to "HigCalendar"),
    entry(CatalogCategory.Selection, "S16" to "HigColorPicker"),
    entry(CatalogCategory.Presentation, "P4" to "HigAlert", "P5" to "HigConfirmationDialog", "P3" to "HigPopover"),
    entry(CatalogCategory.Presentation, "P6" to "HigSheet"),
    entry(CatalogCategory.Navigation, "N1" to "HigNavigationBar", "F6" to "HigScrollEdge", "F7" to "HigScaffold", "F8" to "HigScrollColumn"),
    entry(CatalogCategory.Navigation, "N2" to "HigToolbar"),
    entry(CatalogCategory.Navigation, "N3" to "HigTabBar"),
    entry(CatalogCategory.Navigation, "N4" to "HigSidebar", "N5" to "HigSplitView"),
    entry(CatalogCategory.Navigation, "N6" to "HigAdaptiveTabView"),
    entry(CatalogCategory.Lists, "L1" to "HigList + HigSection", "L2" to "HigListRow", "L3" to "HigDisclosureGroup", "L4" to "HigSwipeActions"),
    entry(CatalogCategory.Lists, "L5" to "HigRefreshControl"),
    entry(
        CatalogCategory.Status, "T1" to "HigProgressBar",
        "T2" to "HigProgressCircle", "T3" to "HigActivityIndicator", "T4" to "HigBadge", "T5" to "HigContentUnavailable",
    ),
)
