package com.example.trace.ui

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.viewpager2.widget.ViewPager2
import com.example.trace.R
import com.example.trace.data.preferences.UserPreferences
import com.example.trace.ui.adapters.OnboardingAdapter
import com.example.trace.ui.adapters.OnboardingSlide
import com.google.android.material.imageview.ShapeableImageView
import kotlinx.coroutines.launch

class OnboardingSlidesFragment : Fragment(R.layout.fragment_onboarding_slides) {

    private lateinit var viewPager: ViewPager2
    private lateinit var indicatorLayout: LinearLayout
    private lateinit var btnNext: Button
    private lateinit var userPreferences: UserPreferences

    // Данные для слайдов
    private val slides = listOf(
        OnboardingSlide(
            imageResId = R.drawable.onboarding_tags,
            title = "Теги",
            description = "Это теги. Они помогают гибко группировать файлы. Можно создавать любое количество тегов, а просмотреть их можно на отдельном экране."
        ),
        OnboardingSlide(
            imageResId = R.drawable.onboarding_tags_edit,
            title = "Связи тегов",
            description = "Теги могут входить в другие теги и включать их в себя. Это помогает группировать файлы по смыслу, просто назначая файлу теги."
        ),
        OnboardingSlide(
            imageResId = R.drawable.onboardong_tree,
            title = "Древо файлов",
            description = "Наглядное отображение всех связей в виде древа на основе тегов."
        )
    )

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        userPreferences = UserPreferences(requireContext())

        viewPager = view.findViewById(R.id.viewPager)
        indicatorLayout = view.findViewById(R.id.indicatorLayout)
        btnNext = view.findViewById(R.id.btnNext)

        // 1. Настройка ViewPager
        viewPager.adapter = OnboardingAdapter(slides)

        // 2. Индикатор
        setupIndicator(slides.size)

        // 3. Смена страниц
        viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                super.onPageSelected(position)
                updateIndicator(position)

                if (position == slides.size - 1) {
                    btnNext.text = "Начать"
                } else {
                    btnNext.text = "Далее"
                }
            }
        })

        // 4. Кнопка "Далее" / "Начать"
        btnNext.setOnClickListener {
            if (viewPager.currentItem < slides.size - 1) {
                viewPager.currentItem = viewPager.currentItem + 1
            } else {
                // Последний слайд -> Сохраняем флаг и переходим на Главную
                viewLifecycleOwner.lifecycleScope.launch {
                    userPreferences.setOnboardingCompleted(true)
                    findNavController().navigate(R.id.action_onboardingSlidesFragment_to_mainGraph)
                }
            }
        }
    }

    private fun setupIndicator(count: Int) {
        indicatorLayout.removeAllViews()
        for (i in 0 until count) {
            val dot = ShapeableImageView(requireContext())
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(8, 0, 8, 0)
            dot.layoutParams = params
            dot.setImageResource(if (i == 0) R.drawable.dot_active else R.drawable.dot_inactive)
            indicatorLayout.addView(dot)
        }
    }

    private fun updateIndicator(currentPosition: Int) {
        for (i in 0 until indicatorLayout.childCount) {
            val dot = indicatorLayout.getChildAt(i) as ShapeableImageView
            dot.setImageResource(if (i == currentPosition) R.drawable.dot_active else R.drawable.dot_inactive)
        }
    }
}