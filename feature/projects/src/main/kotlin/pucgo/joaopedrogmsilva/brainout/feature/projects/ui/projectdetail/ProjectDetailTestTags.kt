// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
// Identificadores de teste Compose compartilhados entre a tela e os
// composables extraídos em :feature:projects/ui/projectdetail. Objeto
// interno no pacote — visível para os componentes extraídos, opaco
// para outros módulos.

package pucgo.joaopedrogmsilva.brainout.feature.projects.ui.projectdetail

object ProjectDetailTestTags {
    const val NEW_TASK_FAB: String = "project_detail_new_task_fab"
    const val DELETE_PROJECT_BUTTON: String = "project_detail_delete_project_button"
    const val NEW_TASK_DIALOG: String = "project_detail_new_task_dialog"
    const val NEW_TASK_TITLE_FIELD: String = "project_detail_new_task_title"
    const val NEW_TASK_SAVE: String = "project_detail_new_task_save"
    const val NEW_TASK_TITLE_ERROR: String = "project_detail_new_task_title_error"
    const val NEW_TASK_PRIORITY_FIELD: String = "project_detail_new_task_priority_field"
    const val NEW_TASK_DUE_DATE_FIELD: String = "project_detail_new_task_due_date_field"
    const val NEW_TASK_HOLIDAY_HINT: String = "project_detail_new_task_holiday_hint"
    const val DEADLINE_CLEAR: String = "deadline_clear"
    const val DEADLINE_PICKER_CONFIRM: String = "deadline_picker_confirm"
    const val TASK_ITEM_MENU: String = "project_detail_task_item_menu"
    const val TASK_ITEM_MENU_DELETE: String = "project_detail_task_item_menu_delete"
    const val TASK_ITEM_MENU_MOVE_DOING: String = "project_detail_task_item_menu_move_doing"
    const val TASK_ITEM_MENU_MOVE_DONE: String = "project_detail_task_item_menu_move_done"
    const val TASK_ITEM_MENU_MOVE_TODO: String = "project_detail_task_item_menu_move_todo"
    const val TASK_ITEM_MENU_CHANGE_PRIORITY: String = "project_detail_task_item_menu_change_priority"

    // DEF-22 — diálogo de renomear tarefa. O item de menu existia
    // apenas depois desta correção; sem estas tags não havia como
    // testar que o `onRenameTask` realmente chega ao ViewModel.
    const val TASK_ITEM_MENU_RENAME: String = "project_detail_task_item_menu_rename"
    const val RENAME_TASK_DIALOG: String = "project_detail_task_rename_dialog"
    const val RENAME_TASK_TITLE_FIELD: String = "project_detail_task_rename_title"
    const val RENAME_TASK_SAVE: String = "project_detail_task_rename_save"
    const val TASK_PRIORITY_DIALOG: String = "project_detail_task_priority_dialog"
    const val TASK_PRIORITY_CHIP_OPTION_PREFIX: String = "project_detail_task_priority_option_"
    const val CHANGE_TASK_PRIORITY_SAVE: String = "project_detail_change_priority_save"
    const val DELETE_TASK_DIALOG: String = "project_detail_delete_task_dialog"
    const val DELETE_TASK_CONFIRM: String = "project_detail_delete_task_confirm"

    // E2.8 — tags de teste para loader e banner de erro.
    const val LOADING: String = "project_detail_loading"
}
