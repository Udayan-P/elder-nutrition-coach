package com.example.eldersnutritioncoach

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.eldersnutritioncoach.databinding.FragmentDailyTipBinding
import com.example.eldersnutritioncoach.network.NetworkModule
import kotlinx.coroutines.launch

/**
 * Displays a daily nutrition tip and supports on-demand refresh.
 */
class DailyTipFragment : Fragment() {
    private var _binding: FragmentDailyTipBinding? = null
    private val binding get() = _binding!!
    private lateinit var prefs: Prefs

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDailyTipBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.backButton.setOnClickListener {
            findNavController().navigateUp()
        }
        prefs = Prefs(requireContext())
        binding.tipInstructions.text =
            "Daily tips are sent at the time you choose in Settings. " +
                "Use the Daily tip reminder switch to turn notifications on or off. " +
                "Tap Next tip for another tip anytime."
        // The Home screen can request the previous tip rather than today's tip.
        val showLastTip = arguments?.getBoolean("show_last_tip", false) ?: false
        val previousTip = if (showLastTip) prefs.getPreviousTipText() else null
        val showPrevious = showLastTip && !previousTip.isNullOrBlank()
        binding.pageTitle.text = getString(
            if (showPrevious) R.string.last_tip_title else R.string.todays_tip_title
        )
        if (showPrevious) {
            binding.tipBody.text = previousTip
        } else {
            showStoredTipOrFetch()
        }

        binding.nextTipButton.setOnClickListener {
            fetchNewTip()
        }
    }

    private fun showStoredTipOrFetch() {
        val stored = prefs.getLastTipText()
        if (!stored.isNullOrBlank()) {
            binding.tipBody.text = stored
        } else {
            fetchNewTip()
        }
    }

    private fun fetchNewTip() {
        binding.tipError.visibility = View.GONE
        binding.tipProgress.visibility = View.VISIBLE

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val currentTip = binding.tipBody.text?.toString()
                var tip = NetworkModule.api.getRandomDailyTip()
                if (!currentTip.isNullOrBlank() && tip.tip == currentTip) {
                    tip = NetworkModule.api.getRandomDailyTip()
                }
                binding.tipBody.text = tip.tip
                prefs.updateTipHistory(tip.tip)
            } catch (e: Exception) {
                binding.tipError.text =
                    "Tip is not available right now. Please try again later."
                binding.tipError.visibility = View.VISIBLE
            } finally {
                binding.tipProgress.visibility = View.GONE
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
