package com.example.spendbloom

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File
import java.io.FileWriter
import java.util.*

class SharedPrefManager(private val context: Context) {
    private val sharedPreferences: SharedPreferences = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()

    companion object {
        private const val PREF_NAME = "spendbloom_prefs"
        private const val KEY_TRANSACTIONS = "transactions"
        private const val KEY_CURRENCY = "currency"
        private const val KEY_MONTHLY_BUDGET = "monthly_budget"
    }

    fun saveTransaction(transaction: Transaction) {
        val transactions = getTransactions().toMutableList()
        val index = transactions.indexOfFirst { it.id == transaction.id }
        if (index >= 0) {
            transactions[index] = transaction
        } else {
            transactions.add(transaction)
        }
        saveTransactions(transactions)
        Log.i("SharedPrefManager", "Saved transaction: ${transaction.title}, ID: ${transaction.id}")
    }

    fun deleteTransaction(transactionId: String) {
        val transactions = getTransactions().toMutableList()
        transactions.removeAll { it.id == transactionId }
        saveTransactions(transactions)
        Log.i("SharedPrefManager", "Deleted transaction ID: $transactionId")
    }

    fun getTransactions(): List<Transaction> {
        val json = sharedPreferences.getString(KEY_TRANSACTIONS, null) ?: return emptyList()
        val type = object : TypeToken<List<Transaction>>() {}.type
        return try {
            val transactions: List<Transaction> = gson.fromJson(json, type)
            Log.i("SharedPrefManager", "Retrieved ${transactions.size} transactions")
            transactions
        } catch (e: Exception) {
            Log.e("SharedPrefManager", "Error parsing transactions JSON: ${e.message}", e)
            emptyList()
        }
    }

    private fun saveTransactions(transactions: List<Transaction>) {
        val json = gson.toJson(transactions)
        sharedPreferences.edit().putString(KEY_TRANSACTIONS, json).apply()
        Log.i("SharedPrefManager", "Saved ${transactions.size} transactions to SharedPreferences")
    }

    fun saveMonthlyBudget(budget: Double) {
        sharedPreferences.edit().putFloat(KEY_MONTHLY_BUDGET, budget.toFloat()).apply()
        Log.i("SharedPrefManager", "Saved budget: $budget")
    }

    fun getMonthlyBudget(): Double {
        return sharedPreferences.getFloat(KEY_MONTHLY_BUDGET, 0f).toDouble()
    }

    fun saveCurrency(currency: String) {
        sharedPreferences.edit().putString(KEY_CURRENCY, currency).apply()
        Log.i("SharedPrefManager", "Saved currency: $currency")
    }

    fun getCurrency(): String {
        return sharedPreferences.getString(KEY_CURRENCY, "$") ?: "$"
    }

    fun exportDataToFile(): Boolean {
        return try {
            val transactions = getTransactions()
            val currency = getCurrency()
            val budget = getMonthlyBudget()
            val data = mapOf(
                "transactions" to transactions,
                "currency" to currency,
                "budget" to budget
            )
            val json = gson.toJson(data)
            Log.i("SharedPrefManager", "Exported JSON: $json")
            val dir = File(context.getExternalFilesDir(null), "spendbloom_backup")
            dir.mkdirs()
            val file = File(dir, "backup_${Date().time}.json")
            FileWriter(file).use { it.write(json) }
            Log.i("SharedPrefManager", "Data exported successfully to ${file.absolutePath}")
            true
        } catch (e: Exception) {
            Log.e("SharedPrefManager", "Export failed: ${e.message}", e)
            false
        }
    }

    fun importDataFromJson(json: String): Boolean {
        return try {
            val type = object : TypeToken<Map<String, Any>>() {}.type
            val data: Map<String, Any> = gson.fromJson(json, type) ?: run {
                Log.e("SharedPrefManager", "Import failed: JSON parsing returned null")
                return false
            }

            // Validate JSON structure
            if (!data.containsKey("transactions") || !data.containsKey("currency") || !data.containsKey("budget")) {
                Log.e("SharedPrefManager", "Import failed: Missing required fields (transactions, currency, budget)")
                return false
            }

            val transactionsType = object : TypeToken<List<Map<String, Any>>>() {}.type
            val transactionMaps: List<Map<String, Any>> = gson.fromJson(gson.toJson(data["transactions"]), transactionsType) ?: run {
                Log.e("SharedPrefManager", "Import failed: Transactions parsing returned null")
                return false
            }

            // Convert maps to Transaction objects with validation
            val transactions = transactionMaps.mapNotNull { map ->
                try {
                    val id = map["id"] as? String ?: run {
                        Log.e("SharedPrefManager", "Invalid transaction: Missing or invalid id")
                        return@mapNotNull null
                    }
                    val title = map["title"] as? String ?: run {
                        Log.e("SharedPrefManager", "Invalid transaction: Missing or invalid title")
                        return@mapNotNull null
                    }
                    val amount = (map["amount"] as? Double) ?: run {
                        Log.e("SharedPrefManager", "Invalid transaction: Missing or invalid amount")
                        return@mapNotNull null
                    }
                    val category = map["category"] as? String ?: run {
                        Log.e("SharedPrefManager", "Invalid transaction: Missing or invalid category")
                        return@mapNotNull null
                    }
                    val date = (map["date"] as? Double)?.toLong() ?: run {
                        Log.e("SharedPrefManager", "Invalid transaction: Missing or invalid date")
                        return@mapNotNull null
                    }
                    val isExpense = map["isExpense"] as? Boolean ?: run {
                        Log.e("SharedPrefManager", "Invalid transaction: Missing or invalid isExpense")
                        return@mapNotNull null
                    }
                    Log.i("SharedPrefManager", "Parsed transaction: $title, Amount: $amount, Date: $date, IsExpense: $isExpense")
                    Transaction(id, title, amount, category, date, isExpense)
                } catch (e: Exception) {
                    Log.e("SharedPrefManager", "Failed to parse transaction: ${e.message}", e)
                    null
                }
            }

            if (transactions.size != transactionMaps.size) {
                Log.e("SharedPrefManager", "Import failed: Some transactions were invalid")
                return false
            }

            val currency = data["currency"] as? String ?: run {
                Log.w("SharedPrefManager", "Currency missing or invalid, defaulting to $")
                "$"
            }
            val budget = (data["budget"] as? Double) ?: run {
                Log.w("SharedPrefManager", "Budget missing or invalid, defaulting to 0.0")
                0.0
            }

            saveTransactions(transactions)
            saveCurrency(currency)
            saveMonthlyBudget(budget)
            Log.i("SharedPrefManager", "Data imported successfully: ${transactions.size} transactions, currency: $currency, budget: $budget")
            true
        } catch (e: Exception) {
            Log.e("SharedPrefManager", "Import failed: ${e.message}", e)
            false
        }
    }
}