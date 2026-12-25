package com.fangyi.freshui

/**
 * 由 `freshui/web/tools/gen_web_resources.py` 从 `freshui/src/main/res` 生成，不要手改。
 *
 * wasmJs 侧没有 AGP 资源管线，这里只复刻 freshui 源码会引用到的 `R.string` / `R.font` 常量，
 * 让同一份 `freshui/src/main/java` 源码不经改动即可在 Web 编译；文案正文见 [com.fangyi.freshui.web.WebResources]。
 */
object R {
    object string {
        const val ai_add_image: Int = 1
        const val ai_take_photo: Int = 2
        const val appearance_accent_blue: Int = 3
        const val appearance_accent_custom: Int = 4
        const val appearance_accent_green: Int = 5
        const val appearance_accent_hyperos: Int = 6
        const val appearance_accent_orange: Int = 7
        const val appearance_accent_pink: Int = 8
        const val appearance_accent_purple: Int = 9
        const val appearance_accent_sdu_red: Int = 10
        const val appearance_accent_teal: Int = 11
        const val appearance_accent_xmu_blue: Int = 12
        const val appearance_theme_dark: Int = 13
        const val appearance_theme_light: Int = 14
        const val appearance_theme_system: Int = 15
        const val cd_ai_add_attachment: Int = 16
        const val cd_ai_remove_pending_image: Int = 17
        const val cd_ai_send: Int = 18
        const val cd_ai_stop: Int = 19
        const val cd_note_card_restore: Int = 20
        const val cd_note_card_unarchive: Int = 21
        const val cd_popup_menu: Int = 22
        const val cd_search_clear: Int = 23
        const val cd_section_collapse: Int = 24
        const val cd_section_expand: Int = 25
        const val cd_web_address_loading: Int = 26
        const val cd_web_address_more: Int = 27
        const val cd_web_address_open: Int = 28
        const val color_select_title: Int = 29
        const val date_select_clear: Int = 30
        const val date_select_title: Int = 31
        const val date_unit_day: Int = 32
        const val date_unit_month: Int = 33
        const val date_unit_year: Int = 34
        const val note_countdown_days: Int = 35
        const val note_countdown_overdue: Int = 36
        const val note_countdown_percent_unit: Int = 37
        const val tag_choosing_course_title: Int = 38
        const val tag_choosing_input_hint: Int = 39
        const val time_select_title: Int = 40
        const val time_unit_hour: Int = 41
        const val time_unit_minute: Int = 42
        const val todo_edit_deselect_all: Int = 43
        const val todo_edit_select_all: Int = 44
        const val web_address_ua_desktop: Int = 45
        const val web_address_ua_mobile: Int = 46
    }

    object font {
        const val source_han_serif_heavy_subset: Int = 1
    }
}
