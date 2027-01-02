package com.curolia.app.ui.moderation

import com.curolia.app.data.RefusedException
import com.curolia.app.data.SupabaseRest
import com.curolia.app.nav.gravatarOfHash
import org.json.JSONArray
import org.json.JSONObject

/*
 * Reporting what other people made and blocking them, by the rules and in the words of the web's
 * `apps/web/src/lib/moderation.ts` and `components/moderation`, so change them together.
 */

/** What can be reported, by the name the database gives it. */
enum class ReportKind(val id: String, val title: String) {
    Profile("profile", "Report profile"),
    Map("map", "Report map"),
    Pin("pin", "Report pin"),
    Comment("comment", "Report comment"),
}

/** Why something is reported (`REPORT_REASONS`). */
enum class ReportReason(val id: String, val label: String) {
    Spam("spam", "Spam or misleading"),
    Harassment("harassment", "Harassment or threats"),
    Hate("hate", "Hate or discrimination"),
    Sexual("sexual", "Sexual content"),
    ChildSafety("child_safety", "Endangers a child"),
    Violence("violence", "Violence or self-harm"),
    Illegal("illegal", "Illegal, or uses someone else's work"),
    Privacy("privacy", "Shares private information"),
    Other("other", "Something else"),
}

/** The longest note that goes with a report. */
const val REPORT_NOTE_MAX = 2000

/** Someone who can be blocked. */
data class Person(val id: String, val name: String)

/** The maker of something, as someone to block: not a visitor without an account and not the person themselves (`reportablePerson`). */
fun reportablePerson(userId: String?, name: String?, viewerId: String?): Person? =
    if (userId.isNullOrEmpty() || userId == viewerId) null else Person(userId, name?.trim()?.ifEmpty { null } ?: "this person")

/** Something to report, and who made it, so that the same form can block them. */
data class ReportTarget(val kind: ReportKind, val id: String, val person: Person? = null)

/** A report as it is filled in. */
data class ReportForm(
    val reason: ReportReason? = null,
    val note: String = "",
    val alsoBlock: Boolean = false,
    val sending: Boolean = false,
    val problem: String? = null,
)

fun reportArguments(target: ReportTarget, reason: ReportReason, note: String): JSONObject = JSONObject()
    .put("p_target_type", target.kind.id)
    .put("p_target_id", target.id)
    .put("p_reason", reason.id)
    .put("p_details", note.trim())

/** Someone the person has blocked, for the list in the settings. */
data class BlockedPerson(val person: Person, val avatarUrl: String?)

fun parseBlockedPeople(json: String): List<BlockedPerson> {
    val rows = JSONArray(json)
    return (0 until rows.length()).map(rows::getJSONObject).map { row ->
        fun text(name: String) = if (row.isNull(name)) null else row.optString(name).trim().ifEmpty { null }
        BlockedPerson(
            Person(row.getString("id"), text("display_name") ?: row.getString("slug")),
            text("avatar_url") ?: text("gravatar_hash")?.let { gravatarOfHash(it) },
        )
    }
}

/** What went wrong, in the database's words when it refused on purpose. */
fun moderationProblem(error: Throwable, fallback: String): String = (error as? RefusedException)?.message ?: fallback

/** Sends reports and reads who is blocked, as the signed-in person. Calls block. */
class ModerationSource(private val rest: SupabaseRest) {
    fun signedIn(): Boolean = rest.userId() != null

    fun report(target: ReportTarget, reason: ReportReason, note: String) {
        rest.rpc("report_content", reportArguments(target, reason, note))
    }

    fun blocked(): List<BlockedPerson> = parseBlockedPeople(rest.rpc("list_blocked_profiles", JSONObject()))

    /** Whether the person answers reports, which is done on the website's `/reports`. */
    fun isAdmin(): Boolean = rest.rpc("is_app_admin", JSONObject()).trim() == "true"
}
