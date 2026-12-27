package com.dailymind.app.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.AlarmClock
import com.composables.icons.lucide.BadgeCheck
import com.composables.icons.lucide.Briefcase
import com.composables.icons.lucide.ChartColumn
import com.composables.icons.lucide.ClipboardCheck
import com.composables.icons.lucide.FileCheck
import com.composables.icons.lucide.FileText
import com.composables.icons.lucide.FlaskConical
import com.composables.icons.lucide.GraduationCap
import com.composables.icons.lucide.Heart
import com.composables.icons.lucide.List
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.NotebookPen
import com.composables.icons.lucide.Package
import com.composables.icons.lucide.Phone
import com.composables.icons.lucide.PiggyBank
import com.composables.icons.lucide.Presentation
import com.composables.icons.lucide.Receipt
import com.composables.icons.lucide.Reply
import com.composables.icons.lucide.Settings
import com.composables.icons.lucide.UserPlus
import com.composables.icons.lucide.Users
import com.dailymind.app.designsystem.theme.CategoryTone
import com.dailymind.app.designsystem.theme.DailyMindTheme

const val CATEGORY_SLOTS = 8

private fun normalise(name: String) = name.trim().lowercase()

/** Which of the theme's eight colours a category uses. Stable: the same name, the same colour. */
fun categorySlot(name: String): Int {
    // FNV-1a: stable across runs and devices, unlike String.hashCode on other platforms.
    var hash = 0x811C9DC5.toInt()
    for (ch in normalise(name)) {
        hash = hash xor ch.code
        hash *= 0x01000193
    }
    return Math.floorMod(hash, CATEGORY_SLOTS)
}

fun categorySlotOrNull(name: String?): Int? = name?.takeIf { it.isNotBlank() }?.let(::categorySlot)

enum class CategoryIcon {
    NOTEBOOK, GRADUATION, EXAM, FLASK, PEOPLE, PHONE, ALARM, RECEIPT, DOCUMENT, BRIEFCASE, PACKAGE,
    PERSON_PLUS, PIGGY_BANK, CHART, REVIEW, APPROVAL, GEAR, HEART, REPLY, PRESENTATION, LIST
}

sealed interface CategoryGlyph {
    data class Icon(val icon: CategoryIcon) : CategoryGlyph
    data class Letter(val letter: String) : CategoryGlyph
}

private val KnownIcons = mapOf(
    "assignments" to CategoryIcon.NOTEBOOK,
    "classes" to CategoryIcon.GRADUATION,
    "training" to CategoryIcon.GRADUATION,
    "exams" to CategoryIcon.EXAM,
    "labs" to CategoryIcon.FLASK,
    "clubs" to CategoryIcon.PEOPLE,
    "meetings" to CategoryIcon.PEOPLE,
    "team meetings" to CategoryIcon.PEOPLE,
    "team syncs" to CategoryIcon.PEOPLE,
    "team" to CategoryIcon.PEOPLE,
    "investor meetings" to CategoryIcon.PEOPLE,
    "client calls" to CategoryIcon.PHONE,
    "deadlines" to CategoryIcon.ALARM,
    "invoices" to CategoryIcon.RECEIPT,
    "proposals" to CategoryIcon.DOCUMENT,
    "client work" to CategoryIcon.BRIEFCASE,
    "projects" to CategoryIcon.BRIEFCASE,
    "work" to CategoryIcon.BRIEFCASE,
    "product" to CategoryIcon.PACKAGE,
    "hiring" to CategoryIcon.PERSON_PLUS,
    "fundraising" to CategoryIcon.PIGGY_BANK,
    "reports" to CategoryIcon.CHART,
    "reviews" to CategoryIcon.REVIEW,
    "approvals" to CategoryIcon.APPROVAL,
    "operations" to CategoryIcon.GEAR,
    "admin" to CategoryIcon.GEAR,
    "personal" to CategoryIcon.HEART,
    "follow-ups" to CategoryIcon.REPLY,
    "demos" to CategoryIcon.PRESENTATION
)

/** What the tile shows: an icon for the role-default categories, otherwise the first letter. */
fun categoryGlyph(name: String?): CategoryGlyph {
    val key = name?.let(::normalise)?.takeIf { it.isNotEmpty() } ?: return CategoryGlyph.Icon(CategoryIcon.LIST)
    KnownIcons[key]?.let { return CategoryGlyph.Icon(it) }
    return CategoryGlyph.Letter((key.firstOrNull(Char::isLetterOrDigit) ?: key.first()).uppercase())
}

private fun CategoryIcon.vector(): ImageVector = when (this) {
    CategoryIcon.NOTEBOOK -> Lucide.NotebookPen
    CategoryIcon.GRADUATION -> Lucide.GraduationCap
    CategoryIcon.EXAM -> Lucide.FileCheck
    CategoryIcon.FLASK -> Lucide.FlaskConical
    CategoryIcon.PEOPLE -> Lucide.Users
    CategoryIcon.PHONE -> Lucide.Phone
    CategoryIcon.ALARM -> Lucide.AlarmClock
    CategoryIcon.RECEIPT -> Lucide.Receipt
    CategoryIcon.DOCUMENT -> Lucide.FileText
    CategoryIcon.BRIEFCASE -> Lucide.Briefcase
    CategoryIcon.PACKAGE -> Lucide.Package
    CategoryIcon.PERSON_PLUS -> Lucide.UserPlus
    CategoryIcon.PIGGY_BANK -> Lucide.PiggyBank
    CategoryIcon.CHART -> Lucide.ChartColumn
    CategoryIcon.REVIEW -> Lucide.ClipboardCheck
    CategoryIcon.APPROVAL -> Lucide.BadgeCheck
    CategoryIcon.GEAR -> Lucide.Settings
    CategoryIcon.HEART -> Lucide.Heart
    CategoryIcon.REPLY -> Lucide.Reply
    CategoryIcon.PRESENTATION -> Lucide.Presentation
    CategoryIcon.LIST -> Lucide.List
}

/** The category's colours in the current theme; neutral when there is no category. */
@Composable
@ReadOnlyComposable
fun categoryTone(name: String?): CategoryTone {
    val slot = categorySlotOrNull(name)
    val tones = DailyMindTheme.colors.categories
    return if (slot == null || tones.isEmpty()) {
        CategoryTone(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.colorScheme.onSurfaceVariant)
    } else {
        tones[slot % tones.size]
    }
}

/** The coloured square at the start of a task or event row. Decorative: the row says the category. */
@Composable
fun CategoryTile(category: String?, modifier: Modifier = Modifier, size: Dp = 36.dp) {
    val tone = categoryTone(category)
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(tone.container),
        contentAlignment = Alignment.Center
    ) {
        CategoryGlyphContent(category, tone.content)
    }
}

/** The category's icon or letter in [tint]. */
@Composable
fun CategoryGlyphContent(category: String?, tint: Color) {
    when (val glyph = categoryGlyph(category)) {
        is CategoryGlyph.Icon -> Icon(glyph.icon.vector(), contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        is CategoryGlyph.Letter -> Text(
            glyph.letter,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
            color = tint
        )
    }
}

/** A small dot in the category's colour, for chips. */
@Composable
fun CategoryDot(category: String?, modifier: Modifier = Modifier) {
    Box(modifier.size(8.dp).clip(CircleShape).background(categoryTone(category).content))
}
