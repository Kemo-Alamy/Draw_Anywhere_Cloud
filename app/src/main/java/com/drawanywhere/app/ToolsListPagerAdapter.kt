package com.drawOn.app

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView

/** ثلاث صفحات لقائمة الأدوات: 6 أدوات أساسية + 5 أدوات إضافية + 4 أشكال جديدة (خط/سهم/مثلث/نجمة) */
class ToolsListPagerAdapter(
    private val onPage1Ready: (View) -> Unit,
    private val onPage2Ready: (View) -> Unit,
    private val onPage3Ready: (View) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private class SimpleHolder(view: View) : RecyclerView.ViewHolder(view)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val layoutId = when (viewType) {
            0 -> R.layout.panel_tools_list_page1
            1 -> R.layout.panel_tools_list_page2
            else -> R.layout.panel_tools_list_page3
        }
        val view = LayoutInflater.from(parent.context).inflate(layoutId, parent, false)
        return SimpleHolder(view)
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (position) {
            0 -> onPage1Ready(holder.itemView)
            1 -> onPage2Ready(holder.itemView)
            else -> onPage3Ready(holder.itemView)
        }
    }

    override fun getItemViewType(position: Int): Int = position
    override fun getItemCount(): Int = 3
}
