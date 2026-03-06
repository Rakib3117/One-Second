package com.focusapp.onesec.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.focusapp.onesec.FocusApplication
import com.focusapp.onesec.R
import com.focusapp.onesec.data.FocusRepository
import com.focusapp.onesec.data.ScheduleRule
import com.focusapp.onesec.databinding.FragmentScheduleBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import kotlinx.coroutines.launch

class ScheduleFragment : Fragment() {

    private var _binding: FragmentScheduleBinding? = null
    private val binding get() = _binding!!
    private lateinit var repository: FocusRepository

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentScheduleBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        repository = FocusRepository((requireActivity().application as FocusApplication).database)

        val adapter = ScheduleAdapter { rule ->
            lifecycleScope.launch { repository.deleteRule(rule) }
        }

        binding.recyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerView.adapter = adapter

        lifecycleScope.launch {
            repository.getAllRules().collect { adapter.submitList(it) }
        }

        binding.fabAddRule.setOnClickListener { showAddRuleFlow() }
    }

    private fun showAddRuleFlow() {
        // Step 1: Pick app
        lifecycleScope.launch {
            val enabledApps = repository.getEnabledApps()
            if (enabledApps.isEmpty()) {
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle("No Blocked Apps")
                    .setMessage("Add apps to block first, then you can set schedules for them.")
                    .setPositiveButton("OK", null)
                    .show()
                return@launch
            }

            val appNames = enabledApps.map { it.appName }.toTypedArray()
            var selectedApp = enabledApps[0]
            var startHour = 9; var startMin = 0
            var endHour = 17; var endMin = 0
            val selectedDays = mutableSetOf(2, 3, 4, 5, 6) // Mon-Fri

            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Select App")
                .setSingleChoiceItems(appNames, 0) { _, i -> selectedApp = enabledApps[i] }
                .setPositiveButton("Set Times") { _, _ ->
                    // Step 2: Pick start time
                    MaterialTimePicker.Builder()
                        .setTimeFormat(TimeFormat.CLOCK_12H)
                        .setHour(startHour).setMinute(startMin)
                        .setTitleText("Block Start Time")
                        .build().also { picker ->
                            picker.addOnPositiveButtonClickListener {
                                startHour = picker.hour; startMin = picker.minute
                                // Step 3: Pick end time
                                MaterialTimePicker.Builder()
                                    .setTimeFormat(TimeFormat.CLOCK_12H)
                                    .setHour(endHour).setMinute(endMin)
                                    .setTitleText("Block End Time")
                                    .build().also { picker2 ->
                                        picker2.addOnPositiveButtonClickListener {
                                            endHour = picker2.hour; endMin = picker2.minute
                                            val rule = ScheduleRule(
                                                packageName = selectedApp.packageName,
                                                label = "${selectedApp.appName} schedule",
                                                daysOfWeek = selectedDays.joinToString(","),
                                                startHour = startHour, startMinute = startMin,
                                                endHour = endHour, endMinute = endMin
                                            )
                                            lifecycleScope.launch { repository.saveRule(rule) }
                                        }
                                        picker2.show(parentFragmentManager, "end_time")
                                    }
                            }
                            picker.show(parentFragmentManager, "start_time")
                        }
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}

class ScheduleAdapter(
    private val onDelete: (ScheduleRule) -> Unit
) : ListAdapter<ScheduleRule, ScheduleAdapter.ViewHolder>(Diff()) {

    inner class ViewHolder(v: View) : RecyclerView.ViewHolder(v) {
        val label: TextView = v.findViewById(R.id.tvRuleLabel)
        val times: TextView = v.findViewById(R.id.tvRuleTimes)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_schedule_rule, parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val rule = getItem(position)
        holder.label.text = rule.label
        holder.times.text = "%02d:%02d – %02d:%02d".format(rule.startHour, rule.startMinute, rule.endHour, rule.endMinute)
        holder.itemView.setOnLongClickListener { onDelete(rule); true }
    }

    class Diff : DiffUtil.ItemCallback<ScheduleRule>() {
        override fun areItemsTheSame(a: ScheduleRule, b: ScheduleRule) = a.id == b.id
        override fun areContentsTheSame(a: ScheduleRule, b: ScheduleRule) = a == b
    }
}
