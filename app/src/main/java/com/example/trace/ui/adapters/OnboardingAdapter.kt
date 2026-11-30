package com.example.trace.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.trace.R

data class OnboardingSlide(
    val imageResId: Int, // Ссылка на drawable (скриншот)
    val title: String,
    val description: String
)

class OnboardingAdapter(private val slides: List<OnboardingSlide>) : RecyclerView.Adapter<OnboardingAdapter.SlideViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SlideViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_onboarding_slide, parent, false)
        return SlideViewHolder(view)
    }

    override fun onBindViewHolder(holder: SlideViewHolder, position: Int) {
        holder.bind(slides[position])
    }

    override fun getItemCount() = slides.size

    inner class SlideViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val ivScreenshot = itemView.findViewById<ImageView>(R.id.ivScreenshot)
        private val tvTitle = itemView.findViewById<TextView>(R.id.tvSlideTitle)
        private val tvDescription = itemView.findViewById<TextView>(R.id.tvSlideDescription)

        fun bind(slide: OnboardingSlide) {
            ivScreenshot.setImageResource(slide.imageResId)
            tvTitle.text = slide.title
            tvDescription.text = slide.description
        }
    }
}