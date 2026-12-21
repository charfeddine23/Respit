package com.example.ui

import com.example.data.LeaveRecord
import com.example.data.PermanenceAssignment
import com.example.data.Personnel
import com.example.util.AppLanguage
import com.example.util.AppStrings

enum class AppAccessRole {
    UNSELECTED,
    USER,
    ADMINISTRATOR
}

enum class UserActivationPhase {
    IDLE,
    CHECKING,
    NEED_KEY,
    PENDING_APPROVAL,
    READY_FOR_PERSONA,
    ERROR
}

data class UserActivationUiState(
    val phase: UserActivationPhase = UserActivationPhase.IDLE,
    val keyCode: String = "",
    val workspaceTitle: String = "",
    val adminUid: String = "",
    val errorKey: String? = null,
    val errorDetail: String? = null
)

enum class UserPostAuthRoute {
    ACTIVATE_KEY,
    PENDING_APPROVAL,
    SELECT_PERSONA,
    ENTER_DASHBOARD
}

enum class AdminActivationPhase {
    IDLE,
    CHECKING,
    NEED_CODE_OR_REQUEST,
    PENDING_APPROVAL,
    BLOCKED_PAUSED,
    BLOCKED_REVOKED,
    ERROR
}

data class AdminActivationUiState(
    val phase: AdminActivationPhase = AdminActivationPhase.IDLE,
    val signedInEmail: String = "",
    val workspaceTitle: String = "",
    val issuedCode: String = "",
    val errorKey: String? = null,
    val errorDetail: String? = null
)

enum class AdminPostAuthRoute {
    ACTIVATION_GATE,
    ENTER_DASHBOARD
}

enum class SortOption(val titleAr: String) {
    RETURN_SOON("الأقرب موعد دخول"),
    OVERDUE_FIRST("المتأخرون أولاً"),
    START_DESC("الأحدث استفادة"),
    NAME_ASC("الاسم (أ - ي)"),
    REG_ASC("رقم التسجيل");

    fun getTitle(lang: AppLanguage): String = when (this) {
        RETURN_SOON -> AppStrings.get("sort_return_soon", lang)
        OVERDUE_FIRST -> AppStrings.get("sort_overdue_first", lang)
        START_DESC -> AppStrings.get("sort_start_desc", lang)
        NAME_ASC -> AppStrings.get("sort_name_asc", lang)
        REG_ASC -> AppStrings.get("sort_reg_asc", lang)
    }
}

data class DashboardStats(
    val total: Int = 0,
    val atHome: Int = 0,
    val returningToday: Int = 0,
    val overdue: Int = 0,
    val onDuty: Int = 0,
    val upcoming: Int = 0,
    val eligible: Int = 0,
    val scheduledUpcoming: Int = 0
)

sealed class UndoAction(val description: String) {
    data class Deleted(val personnel: Personnel) : UndoAction("تراجع عن حذف فرد")
    data class Updated(val previous: Personnel) : UndoAction("تراجع عن تعديل بيانات")
    data class Added(val id: Long) : UndoAction("تراجع عن إضافة فرد")
    data class ReturnedToDuty(val previous: Personnel) : UndoAction("تراجع عن استئناف العمل")
    data class ExtendedLeave(
        val previousPersonnel: Personnel?,
        val previousLeave: LeaveRecord?
    ) : UndoAction("تراجع عن تمديد الإجازة")
    data class DeletedLeave(
        val leave: LeaveRecord,
        val previousPersonnel: Personnel?
    ) : UndoAction("تراجع عن حذف سجل الإجازة")
    data class ConfirmedScheduledLeave(
        val previousPersonnel: Personnel?,
        val previousLeave: LeaveRecord
    ) : UndoAction("تراجع عن تأكيد الإجازة المجدولة")
    data class Imported(
        val previousList: List<Personnel>,
        val previousPermanence: List<PermanenceAssignment> = emptyList(),
        val previousCustomOrderIds: List<Long> = emptyList()
    ) : UndoAction("تراجع عن استيراد البيانات")

    fun getDescription(lang: AppLanguage): String = when (this) {
        is Deleted -> AppStrings.get("undo_deleted", lang)
        is Updated -> AppStrings.get("undo_updated", lang)
        is Added -> AppStrings.get("undo_added", lang)
        is ReturnedToDuty -> AppStrings.get("undo_returned", lang)
        is ExtendedLeave -> AppStrings.get("undo_extended", lang)
        is DeletedLeave -> AppStrings.get("undo_deleted_leave", lang)
        is ConfirmedScheduledLeave -> AppStrings.get("undo_confirmed_leave", lang)
        is Imported -> AppStrings.get("undo_imported", lang)
    }
}

internal data class FilterParams(
    val query: String,
    val rank: String,
    val status: String,
    val sort: SortOption,
    val threshold: Int,
    val lang: AppLanguage
)

internal data class Tuple4NotifScope(
    val pinned: Set<String>,
    val dismissed: Set<String>,
    val role: AppAccessRole,
    val selectedUserPid: Long
)

internal data class PermanenceReactiveSnapshot(
    val personnelList: List<Personnel>,
    val leavesList: List<LeaveRecord>,
    val orderIds: List<Long>,
    val todayStart: Long
)
