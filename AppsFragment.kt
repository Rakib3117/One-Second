package com.focusapp.onesec.ui

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.focusapp.onesec.FocusApplication
import com.focusapp.onesec.R
import com.focusapp.onesec.data.BlockedApp
import com.focusapp.onesec.data.FocusRepository
import com.focusapp.onesec.databinding.FragmentAppsBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.slider.Slider
import com.google.android.material.switchmaterial.SwitchMaterial
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppsFragment : Fragment() {

    private var _binding: FragmentAppsBinding? = null
    private val binding get() = _binding!!
    private lateinit var repository: FocusRepository
    private lateinit var adapter: BlockedAppAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAppsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        repository = FocusRepository((requireActivity().application as FocusApplication).database)

        adapter = BlockedAppAdapter(
            onToggle = { app, enabled ->
                lifecycleScope.launch { repository.toggleApp(app.packageName, enabled) }
            },
            onEdit = { app -> showEditDialog(app) },
            onDelete = { app ->
                lifecycleScope.launch { repository.removeBlockedApp(app) }
            }
        )

        binding.recyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerView.adapter = adapter

        lifecycleScope.launch {
            repository.getAllBlockedApps().collect { adapter.submitList(it) }
        }

        binding.fabAddApp.setOnClickListener { showPickAppDialog() }
    }

    private fun showPickAppDialog() {
        lifecycleScope.launch {
            val installedApps = withContext(Dispatchers.IO) {
                requireContext().packageManager
                    .getInstalledApplications(PackageManager.GET_META_DATA)
                    .filter { it.flags and ApplicationInfo.FLAG_SYSTEM == 0 }
                    .sortedBy { requireContext().packageManager.getApplicationLabel(it).toString() }
            }
            val labels = installedApps.map {
                requireContext().packageManager.getApplicationLabel(it).toString()
            }.toTypedArray()

            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Select App to Block")
                .setItems(labels) { _, index ->
                    val appInfo = installedApps[index]
                    val blockedApp = BlockedApp(
                        packageName = appInfo.packageName,
                        appName = labels[index],
                        isEnabled = true,
                        delaySeconds = 5
                    )
                    lifecycleScope.launch { repository.addBlockedApp(blockedApp) }
                }
                .show()
        }
    }

    private fun showEditDialog(app: BlockedApp) {
        val dialogView = layoutInflater.inflate(R.layout.dialog_edit_app, null)
        dialogView.findViewById<TextView>(R.id.tvAppName).text = app.appName
        val slider = dialogView.findViewById<Slider>(R.id.sliderDelay)
        slider.value = app.delaySeconds.toFloat()
        val etMessage = dialogView.findViewById<com.google.android.material.textfield.TextInputEditText>(R.id.etCustomMessage)
        etMessage.setText(app.customMessage)
        val switchSession = dialogView.findViewById<com.google.android.material.switchmaterial.SwitchMaterial>(R.id.switchSessionTimer)
        switchSession.isChecked = app.useSessionTimer
        val sliderLock = dialogView.findViewById<Slider>(R.id.sliderLockCooldown)
        sliderLock.value = app.lockCooldownMinutes.toFloat()

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Edit Rule")
            .setView(dialogView)
            .setPositiveButton("Save") { _, _ ->
                lifecycleScope.launch {
                    repository.addBlockedApp(
                        app.copy(
                            delaySeconds = slider.value.toInt(),
                            customMessage = etMessage.text?.toString()?.trim() ?: "",
                            useSessionTimer = switchSession.isChecked,
                            lockCooldownMinutes = sliderLock.value.toInt()
                        )
                    )
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

// ─── Adapter ─────────────────────────────────────────────────────────────────

class BlockedAppAdapter(
    private val onToggle: (BlockedApp, Boolean) -> Unit,
    private val onEdit: (BlockedApp) -> Unit,
    private val onDelete: (BlockedApp) -> Unit
) : ListAdapter<BlockedApp, BlockedAppAdapter.ViewHolder>(DiffCallback()) {

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val icon: ImageView = itemView.findViewById(R.id.ivAppIcon)
        val name: TextView = itemView.findViewById(R.id.tvAppName)
        val delay: TextView = itemView.findViewById(R.id.tvDelay)
        val toggle: SwitchMaterial = itemView.findViewById(R.id.switchEnabled)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_blocked_app, parent, false)
        return ViewHolder(v)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val app = getItem(position)
        holder.name.text = app.appName
        holder.delay.text = "${app.delaySeconds}s delay"
        holder.toggle.isChecked = app.isEnabled
        holder.toggle.setOnCheckedChangeListener { _, checked -> onToggle(app, checked) }
        holder.itemView.setOnClickListener { onEdit(app) }
        holder.itemView.setOnLongClickListener { onDelete(app); true }

        try {
            val icon = holder.itemView.context.packageManager.getApplicationIcon(app.packageName)
            holder.icon.setImageDrawable(icon)
        } catch (e: Exception) {
            holder.icon.setImageResource(R.drawable.ic_app_placeholder)
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<BlockedApp>() {
        override fun areItemsTheSame(a: BlockedApp, b: BlockedApp) = a.packageName == b.packageName
        override fun areContentsTheSame(a: BlockedApp, b: BlockedApp) = a == b
    }
}
