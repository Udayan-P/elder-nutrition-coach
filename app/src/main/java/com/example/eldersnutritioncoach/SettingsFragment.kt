package com.example.eldersnutritioncoach

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.text.format.DateFormat
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TimePicker
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.core.view.children
import androidx.navigation.fragment.findNavController
import java.util.Calendar
import com.example.eldersnutritioncoach.databinding.FragmentSettingsBinding

/**
 * Settings screen for reminders, dietary preferences, and disclaimer access.
 */
class SettingsFragment : Fragment() {
    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!
    private lateinit var prefs: Prefs

    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                scheduleDailyTip()
            } else {
                binding.switchDailyTip.isChecked = false
                prefs.setDailyTipReminder(false)
                Toast.makeText(
                    requireContext(),
                    "Notification permission is required for daily tips.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        prefs = Prefs(requireContext())
        binding.backButton.setOnClickListener {
            findNavController().navigateUp()
        }

        binding.switchHydration.isChecked = prefs.getHydrationReminder()
        binding.switchDailyTip.isChecked = prefs.getDailyTipReminder()
        updateDailyTipTimeButton()

        applySelectedDietPrefs()

        binding.switchHydration.setOnCheckedChangeListener { _, isChecked ->
            prefs.setHydrationReminder(isChecked)
        }
        binding.switchDailyTip.setOnCheckedChangeListener { _, isChecked ->
            prefs.setDailyTipReminder(isChecked)
            if (isChecked) {
                ensureNotificationPermissionAndSchedule()
            } else {
                DailyTipScheduler.cancel(requireContext())
            }
        }

        binding.dailyTipTimeButton.setOnClickListener {
            showTimePicker()
        }

        binding.dietChipGroup.setOnCheckedStateChangeListener { _, _ ->
            val tags = buildSelectedDietTags()
            prefs.setDietPrefs(tags)
        }

        binding.viewDisclaimerButton.setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle("Important Safety Information")
                .setMessage(ContentRepository.disclaimerText)
                .setPositiveButton("OK", null)
                .show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun showTimePicker() {
        val hour = prefs.getDailyTipHour()
        val minute = prefs.getDailyTipMinute()
        val is24Hour = DateFormat.is24HourFormat(requireContext())
        val dialog = android.app.TimePickerDialog(
            requireContext(),
            { _: TimePicker, selectedHour: Int, selectedMinute: Int ->
                prefs.setDailyTipTime(selectedHour, selectedMinute)
                updateDailyTipTimeButton()
                if (prefs.getDailyTipReminder()) {
                    scheduleDailyTip()
                }
            },
            hour,
            minute,
            is24Hour
        )
        dialog.show()
    }

    private fun updateDailyTipTimeButton() {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, prefs.getDailyTipHour())
            set(Calendar.MINUTE, prefs.getDailyTipMinute())
            set(Calendar.SECOND, 0)
        }
        val formatted = DateFormat.getTimeFormat(requireContext()).format(cal.time)
        binding.dailyTipTimeButton.text = formatted
    }

    // Android 13+ requires a runtime notification permission.
    private fun ensureNotificationPermissionAndSchedule() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        scheduleDailyTip()
    }

    private fun scheduleDailyTip() {
        DailyTipScheduler.schedule(
            requireContext(),
            prefs.getDailyTipHour(),
            prefs.getDailyTipMinute()
        )
    }

    private fun applySelectedDietPrefs() {
        val selected = prefs.getDietPrefs().toSet()
        binding.dietChipGroup.children.forEach { view ->
            val chip = view as? com.google.android.material.chip.Chip ?: return@forEach
            chip.isChecked = when (chip.id) {
                R.id.chip_diabetic -> selected.contains("diabetes_friendly")
                R.id.chip_low_sodium -> selected.contains("low_salt")
                R.id.chip_vegetarian -> selected.contains("vegetarian")
                R.id.chip_high_protein -> selected.contains("high_protein")
                R.id.chip_high_fiber -> selected.contains("high_fiber")
                R.id.chip_low_cholesterol -> selected.contains("cholesterol_friendly")
                R.id.chip_easy -> selected.contains("easy")
                else -> false
            }
        }
    }

    private fun buildSelectedDietTags(): List<String> {
        val tags = mutableListOf<String>()
        binding.dietChipGroup.children.forEach { view ->
            val chip = view as? com.google.android.material.chip.Chip ?: return@forEach
            if (!chip.isChecked) return@forEach
            when (chip.id) {
                R.id.chip_diabetic -> tags.add("diabetes_friendly")
                R.id.chip_low_sodium -> tags.add("low_salt")
                R.id.chip_vegetarian -> tags.add("vegetarian")
                R.id.chip_high_protein -> tags.add("high_protein")
                R.id.chip_high_fiber -> tags.add("high_fiber")
                R.id.chip_low_cholesterol -> tags.add("cholesterol_friendly")
                R.id.chip_easy -> tags.add("easy")
            }
        }
        return tags
    }
}
