package org.schabi.newpipe.fragments.list.search

import android.content.Context
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.Spinner
import androidx.appcompat.app.AlertDialog
import org.schabi.newpipe.R
import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.time.OffsetDateTime
import java.time.temporal.ChronoUnit

/**
 * Keeps search results that were uploaded within, or longer ago than, a time span: "newer than
 * 2 weeks", "older than 1 year". Results only carry YouTube's rough "3 weeks ago" dates, so the
 * edges are approximate. Results without a date (live streams, channels, playlists) stay.
 */
data class UploadAgeFilter(val newer: Boolean, val amount: Int, val unit: Unit) {

    enum class Unit(val chrono: ChronoUnit, val label: Int) {
        DAYS(ChronoUnit.DAYS, R.string.age_unit_days),
        WEEKS(ChronoUnit.WEEKS, R.string.age_unit_weeks),
        MONTHS(ChronoUnit.MONTHS, R.string.age_unit_months),
        YEARS(ChronoUnit.YEARS, R.string.age_unit_years),
    }

    fun matches(item: InfoItem): Boolean {
        if (item !is StreamInfoItem) {
            return true
        }
        val date = item.uploadDate?.offsetDateTime() ?: return true
        val border = OffsetDateTime.now().minus(amount.toLong(), unit.chrono)
        return if (newer) date.isAfter(border) else date.isBefore(border)
    }

    fun describe(context: Context): String {
        val span = "$amount ${context.getString(unit.label).lowercase()}"
        return context.getString(
            if (newer) R.string.age_filter_active_newer else R.string.age_filter_active_older,
            span
        )
    }

    companion object {
        private val PRESETS = listOf(
            UploadAgeFilter(true, 1, Unit.WEEKS),
            UploadAgeFilter(true, 1, Unit.MONTHS),
            UploadAgeFilter(true, 3, Unit.MONTHS),
            UploadAgeFilter(true, 1, Unit.YEARS),
            UploadAgeFilter(false, 1, Unit.YEARS),
            UploadAgeFilter(false, 3, Unit.YEARS),
        )

        /** Asks for a filter. [onPicked] gets null for "any time". */
        fun ask(context: Context, current: UploadAgeFilter?, onPicked: (UploadAgeFilter?) -> kotlin.Unit) {
            val labels = ArrayList<String>()
            labels += context.getString(R.string.age_any_time)
            PRESETS.forEach { labels += it.describe(context) }
            labels += context.getString(R.string.age_custom)
            val checked = when {
                current == null -> 0
                current in PRESETS -> PRESETS.indexOf(current) + 1
                else -> labels.size - 1
            }
            AlertDialog.Builder(context)
                .setTitle(R.string.age_filter_title)
                .setSingleChoiceItems(labels.toTypedArray(), checked) { dialog, which ->
                    dialog.dismiss()
                    when (which) {
                        0 -> onPicked(null)
                        labels.size - 1 -> askCustom(context, current, onPicked)
                        else -> onPicked(PRESETS[which - 1])
                    }
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }

        private fun askCustom(
            context: Context,
            current: UploadAgeFilter?,
            onPicked: (UploadAgeFilter?) -> kotlin.Unit,
        ) {
            val dp = context.resources.displayMetrics.density
            val pad = (20 * dp).toInt()
            val column = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(pad, pad / 2, pad, 0)
            }
            val newerButton = RadioButton(context).apply {
                id = 1
                setText(R.string.age_newer_than)
            }
            val olderButton = RadioButton(context).apply {
                id = 2
                setText(R.string.age_older_than)
            }
            val group = RadioGroup(context).apply {
                orientation = RadioGroup.HORIZONTAL
                addView(newerButton)
                addView(olderButton)
                check(if (current?.newer == false) 2 else 1)
            }
            val number = EditText(context).apply {
                inputType = InputType.TYPE_CLASS_NUMBER
                setText((current?.amount ?: 2).toString())
                setSelection(text.length)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val units = Unit.entries
            val spinner = Spinner(context).apply {
                adapter = ArrayAdapter(
                    context, android.R.layout.simple_spinner_dropdown_item,
                    units.map { context.getString(it.label) }
                )
                setSelection(units.indexOf(current?.unit ?: Unit.MONTHS))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.4f)
            }
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(number)
                addView(spinner)
            }
            column.addView(group)
            column.addView(row)
            AlertDialog.Builder(context)
                .setTitle(R.string.age_custom)
                .setView(column)
                .setPositiveButton(android.R.string.ok) { _, _ ->
                    val amount = number.text.toString().toIntOrNull()?.coerceIn(1, 999) ?: 1
                    onPicked(
                        UploadAgeFilter(group.checkedRadioButtonId != 2, amount, units[spinner.selectedItemPosition])
                    )
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }
    }
}
