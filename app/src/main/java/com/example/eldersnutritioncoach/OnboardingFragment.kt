package com.example.eldersnutritioncoach

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.example.eldersnutritioncoach.databinding.FragmentOnboardingBinding
import com.google.android.material.chip.Chip
import androidx.core.view.children

/**
 * Captures consent and dietary preferences before the user enters the app.
 */
class OnboardingFragment : Fragment() {
    private var _binding: FragmentOnboardingBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentOnboardingBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.disclaimerBody.text = ContentRepository.disclaimerText

        binding.continueButton.setOnClickListener {
            if (!binding.checkboxAck.isChecked) {
                Toast.makeText(
                    requireContext(),
                    "Please confirm the safety information",
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }

            val selectedTags = buildSelectedDietTags()

            val prefs = Prefs(requireContext())
            prefs.setOnboardingComplete(true)
            prefs.setDietPrefs(selectedTags)

            findNavController().navigate(R.id.action_onboarding_to_home)
        }
    }

    // Normalizes chip selections into backend tag identifiers.
    private fun buildSelectedDietTags(): List<String> {
        val tags = mutableListOf<String>()
        binding.dietChipGroup.children.forEach { view ->
            val chip = view as? Chip ?: return@forEach
            if (!chip.isChecked) return@forEach
            when (chip.id) {
                R.id.chip_diabetic -> tags.add("diabetes_friendly")
                R.id.chip_low_sodium -> tags.add("low_salt")
                R.id.chip_vegetarian -> tags.add("vegetarian")
                R.id.chip_high_fiber -> tags.add("high_fiber")
                R.id.chip_low_cholesterol -> tags.add("cholesterol_friendly")
                R.id.chip_easy -> tags.add("easy")
                R.id.chip_high_protein -> tags.add("high_protein")
            }
        }
        return tags
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
