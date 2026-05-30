package com.emotiondiary.ui.home

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.AnimationUtils
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.emotiondiary.R
import com.emotiondiary.data.entity.DiaryEntry
import com.emotiondiary.utils.MoodColorUtils
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * DiaryAdapter — ListAdapter for the Home and Search screen RecyclerView.
 *
 * UX enhancements (v2):
 *  - Staggered slide-up + fade-in entrance animation for each item
 *  - Animation runs once per item position (guarded by lastAnimatedPosition)
 *  - Click listener injected via constructor lambda
 */
class DiaryAdapter(
    private val onItemClick: (DiaryEntry) -> Unit
) : ListAdapter<DiaryEntry, DiaryAdapter.ViewHolder>(DiaryDiffCallback()) {

    // Track last animated position to avoid re-animating on DiffUtil partial updates
    private var lastAnimatedPosition = -1

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_diary_entry, parent, false)
        return ViewHolder(view, onItemClick)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
        // Staggered entrance: only animate items appearing for the first time
        if (position > lastAnimatedPosition) {
            val anim = AnimationUtils.loadAnimation(holder.itemView.context, R.anim.item_slide_up)
            anim.startOffset = (position * 50L).coerceAtMost(300L) // cap at 300ms total delay
            holder.itemView.startAnimation(anim)
            lastAnimatedPosition = position
        }
    }

    /** Reset animation tracking when the list is replaced entirely. */
    override fun submitList(list: List<DiaryEntry>?) {
        lastAnimatedPosition = -1
        // Pinned entries float to the top, then newest-first within each group
        val sorted = list?.sortedWith(compareByDescending<DiaryEntry> { it.isPinned }.thenByDescending { it.date })
        super.submitList(sorted)
    }

    class ViewHolder(
        itemView: View,
        private val onItemClick: (DiaryEntry) -> Unit
    ) : RecyclerView.ViewHolder(itemView) {

        private val tvDate: TextView      = itemView.findViewById(R.id.tv_item_date)
        private val tvContent: TextView   = itemView.findViewById(R.id.tv_item_content)
        private val chipMood: TextView    = itemView.findViewById(R.id.chip_item_mood)
        private val tvMoodEmoji: TextView = itemView.findViewById(R.id.tv_item_mood_emoji)
        private val ivBookmark: ImageView = itemView.findViewById(R.id.iv_item_bookmark)

        fun bind(entry: DiaryEntry) {
            tvDate.text    = DATE_FORMATTER.format(Instant.ofEpochMilli(entry.date))
            tvContent.text = entry.content
            MoodColorUtils.applyMoodChip(chipMood, entry.mood, itemView.context)
            tvMoodEmoji.text = MoodColorUtils.moodEmoji(entry.mood)
            ivBookmark.visibility = if (entry.isPinned) View.VISIBLE else View.GONE
            itemView.setOnClickListener { onItemClick(entry) }
        }

        companion object {
            private val DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter
                .ofPattern("dd/MM/yyyy", Locale.getDefault())
                .withZone(ZoneId.systemDefault())
        }
    }
}

class DiaryDiffCallback : DiffUtil.ItemCallback<DiaryEntry>() {
    override fun areItemsTheSame(oldItem: DiaryEntry, newItem: DiaryEntry): Boolean =
        oldItem.id == newItem.id

    override fun areContentsTheSame(oldItem: DiaryEntry, newItem: DiaryEntry): Boolean =
        oldItem == newItem
}
