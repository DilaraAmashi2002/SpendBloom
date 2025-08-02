package com.example.spendbloom

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.google.android.material.progressindicator.CircularProgressIndicator
import java.io.File
import java.util.*

class PlanFragment : Fragment() {

    private lateinit var sharedPrefManager: SharedPrefManager
    private lateinit var budgetText: TextView
    private lateinit var spentText: TextView
    private lateinit var remainingText: TextView
    private lateinit var progressCircle: CircularProgressIndicator
    private lateinit var currencyText: TextView
    private lateinit var viewModel: TransactionViewModel
    private lateinit var importButton: Button

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_plan, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        sharedPrefManager = SharedPrefManager(requireContext())
        viewModel = ViewModelProvider(requireActivity())[TransactionViewModel::class.java]

        budgetText = view.findViewById(R.id.tv_plan_budget)
        spentText = view.findViewById(R.id.tv_plan_spent)
        remainingText = view.findViewById(R.id.tv_plan_remaining)
        progressCircle = view.findViewById(R.id.progress_plan)
        currencyText = view.findViewById(R.id.tv_plan_currency)

        val setBudgetButton = view.findViewById<Button>(R.id.btn_set_plan)
        val budgetInput = view.findViewById<EditText>(R.id.et_plan_amount)
        val setCurrencyButton = view.findViewById<Button>(R.id.btn_set_currency)
        val currencyInput = view.findViewById<EditText>(R.id.et_currency_symbol)
        val exportButton = view.findViewById<Button>(R.id.btn_export)
        importButton = view.findViewById<Button>(R.id.btn_import)

        setBudgetButton.setOnClickListener {
            val budgetText = budgetInput.text.toString().trim()
            if (budgetText.isEmpty()) {
                showErrorToast("Enter a budget amount")
                return@setOnClickListener
            }
            try {
                val budget = budgetText.toDouble()
                sharedPrefManager.saveMonthlyBudget(budget)
                updatePlanInfo()
                budgetInput.text.clear()
                Toast.makeText(requireContext(), "Budget set!", Toast.LENGTH_SHORT).show()
            } catch (e: NumberFormatException) {
                Log.e("PlanFragment", "Invalid budget amount: ${budgetText}", e)
                showErrorToast("Invalid amount")
            }
        }

        setCurrencyButton.setOnClickListener {
            val currency = currencyInput.text.toString().trim()
            if (currency.isEmpty()) {
                showErrorToast("Enter a currency symbol")
                return@setOnClickListener
            }
            sharedPrefManager.saveCurrency(currency)
            updatePlanInfo()
            currencyInput.text.clear()
            Toast.makeText(requireContext(), "Currency updated!", Toast.LENGTH_SHORT).show()
        }

        exportButton.setOnClickListener {
            if (sharedPrefManager.exportDataToFile()) {
                Toast.makeText(requireContext(), "Data exported to storage", Toast.LENGTH_LONG).show()
            } else {
                Log.e("PlanFragment", "Export failed")
                showErrorToast("Export failed")
            }
        }

        importButton.setOnClickListener {
            Log.i("PlanFragment", "Import Data button clicked")
            Toast.makeText(requireContext(), "Importing latest backup...", Toast.LENGTH_SHORT).show()
            importButton.isEnabled = false
            importLatestBackup()
        }

        updatePlanInfo()
    }

    private fun importLatestBackup() {
        try {
            val backupDir = File(context?.getExternalFilesDir(null), "spendbloom_backup")
            if (!backupDir.exists() || !backupDir.isDirectory) {
                Log.w("PlanFragment", "Backup directory does not exist: ${backupDir.absolutePath}")
                showErrorToast("No backups found")
                importButton.isEnabled = true
                return
            }

            val jsonFiles = backupDir.listFiles { file -> file.name.endsWith(".json") }
            if (jsonFiles.isNullOrEmpty()) {
                Log.w("PlanFragment", "No JSON files found in ${backupDir.absolutePath}")
                showErrorToast("No backups found")
                importButton.isEnabled = true
                return
            }

            // Find the newest file based on timestamp in filename (backup_[timestamp].json)
            val latestFile = jsonFiles.maxByOrNull { file ->
                val timestampStr = file.name.removePrefix("backup_").removeSuffix(".json")
                try {
                    timestampStr.toLong()
                } catch (e: NumberFormatException) {
                    0L
                }
            }
            if (latestFile == null) {
                Log.w("PlanFragment", "No valid JSON files found in ${backupDir.absolutePath}")
                showErrorToast("No valid backups found")
                importButton.isEnabled = true
                return
            }

            Log.i("PlanFragment", "Selected latest backup: ${latestFile.absolutePath}")
            val json = latestFile.readText()
            Log.i("PlanFragment", "Raw JSON content: $json")
            if (sharedPrefManager.importDataFromJson(json)) {
                Log.i("PlanFragment", "Import successful, notifying ViewModel")
                viewModel.notifyDataImported()
                updatePlanInfo()
                Toast.makeText(requireContext(), "Data imported! Check Spend tab for transactions.", Toast.LENGTH_LONG).show()
            } else {
                Log.e("PlanFragment", "Import failed: Invalid JSON structure or data")
                showErrorToast("Import failed: Invalid data format")
            }
        } catch (e: Exception) {
            Log.e("PlanFragment", "Error importing backup: ${e.message}", e)
            showErrorToast("Error importing backup: ${e.message}")
        } finally {
            importButton.isEnabled = true
        }
    }

    private fun showErrorToast(message: String) {
        val toast = Toast.makeText(requireContext(), message, Toast.LENGTH_LONG)
        toast.view?.backgroundTintList = ContextCompat.getColorStateList(requireContext(), R.color.crimson_red)
        toast.show()
    }

    private fun updatePlanInfo() {
        val currency = sharedPrefManager.getCurrency()
        currencyText.text = currency

        val budget = sharedPrefManager.getMonthlyBudget()
        budgetText.text = "$currency${String.format("%.2f", budget)}"

        val currentMonth = Calendar.getInstance().get(Calendar.MONTH)
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)
        val expenses = sharedPrefManager.getTransactions()
            .filter { it.isExpense &&
                    Calendar.getInstance().apply { timeInMillis = it.date }.let { cal ->
                        cal.get(Calendar.MONTH) == currentMonth && cal.get(Calendar.YEAR) == currentYear
                    } }
            .sumByDouble { it.amount }

        spentText.text = "$currency${String.format("%.2f", expenses)}"
        val remaining = budget - expenses
        remainingText.text = "$currency${String.format("%.2f", remaining)}"

        if (budget > 0) {
            val progress = ((expenses / budget) * 100).toInt().coerceIn(0, 100)
            progressCircle.progress = progress
            when {
                progress >= 100 -> {
                    showErrorToast("Budget exceeded!")
                }
                progress >= 80 -> {
                    showErrorToast("Nearing budget limit!")
                }
            }
        } else {
            progressCircle.progress = 0
        }
    }

    override fun onResume() {
        super.onResume()
        importButton.isEnabled = true
        updatePlanInfo()
    }
}