package com.focusapp.onesec.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.focusapp.onesec.FocusApplication
import com.focusapp.onesec.data.FocusRepository
import com.focusapp.onesec.databinding.FragmentHomeBinding
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private lateinit var repository: FocusRepository

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        repository = FocusRepository((requireActivity().application as FocusApplication).database)
        loadStats()
        observeRecentEvents()
    }

    private fun loadStats() {
        lifecycleScope.launch {
            val (total, turnedBack) = repository.getTodayStats()
            binding.tvTotalInterceptions.text = total.toString()
            binding.tvTurnedBack.text = turnedBack.toString()
            val pct = if (total > 0) (turnedBack * 100 / total) else 0
            binding.tvSuccessRate.text = "$pct%"
        }
    }

    private fun observeRecentEvents() {
        lifecycleScope.launch {
            repository.getRecentEvents(7).collect { events ->
                setupWeeklyChart(events)
            }
        }
    }

    private fun setupWeeklyChart(events: List<com.focusapp.onesec.data.InterceptEvent>) {
        val dayLabels = mutableListOf<String>()
        val entries = mutableListOf<BarEntry>()
        val cal = Calendar.getInstance()
        val sdf = SimpleDateFormat("EEE", Locale.getDefault())

        for (i in 6 downTo 0) {
            cal.timeInMillis = System.currentTimeMillis() - i * 86_400_000L
            val startOfDay = cal.apply {
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
            }.timeInMillis
            val endOfDay = startOfDay + 86_400_000L
            val count = events.count { it.timestamp in startOfDay until endOfDay }.toFloat()
            entries.add(BarEntry((6 - i).toFloat(), count))
            dayLabels.add(sdf.format(cal.time))
        }

        val dataSet = BarDataSet(entries, "Interceptions").apply {
            color = requireContext().getColor(com.focusapp.onesec.R.color.primary_color)
            setDrawValues(false)
        }

        binding.barChart.apply {
            data = BarData(dataSet)
            xAxis.valueFormatter = IndexAxisValueFormatter(dayLabels)
            xAxis.granularity = 1f
            axisRight.isEnabled = false
            description.isEnabled = false
            legend.isEnabled = false
            animateY(500)
            invalidate()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
