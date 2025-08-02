package com.example.spendbloom

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Spinner
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.util.*

import com.example.spendbloom.Transaction

class BloomFragment : Fragment() {

    private lateinit var sharedPrefManager: SharedPrefManager
    private lateinit var categoryAdapter: CategoryAdapter
    private val categoryTotals = mutableListOf<CategoryTotal>()
    private var selectedPeriod = "This Month"

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_bloom, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        sharedPrefManager = SharedPrefManager(requireContext())

        val recyclerView = view.findViewById<RecyclerView>(R.id.categories_recycler_view)
        categoryAdapter = CategoryAdapter(categoryTotals, sharedPrefManager.getCurrency())
        recyclerView.layoutManager = GridLayoutManager(requireContext(), 2)
        recyclerView.adapter = categoryAdapter

        val periodSpinner = view.findViewById<Spinner>(R.id.spinner_timeframe)
        val periods = resources.getStringArray(R.array.period_array)
        val adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, periods)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        periodSpinner.adapter = adapter

        periodSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                selectedPeriod = periods[position]
                updateCategoryInsights()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        updateCategoryInsights()
    }

    private fun updateCategoryInsights() {
        val transactions = sharedPrefManager.getTransactions().filter { it.isExpense }
        val filtered = filterByPeriod(transactions)
        val categoryMap = filtered.groupBy { it.category }
            .mapValues { entry -> entry.value.sumByDouble { it.amount } }

        categoryTotals.clear()
        categoryTotals.addAll(categoryMap.map { CategoryTotal(it.key, it.value) }
            .sortedByDescending { it.amount })
        categoryAdapter.notifyDataSetChanged()

        view?.findViewById<TextView>(R.id.tv_total_spend)?.text =
            "${sharedPrefManager.getCurrency()}${String.format("%.2f", filtered.sumByDouble { it.amount })}"
        view?.findViewById<TextView>(R.id.tv_timeframe_title)?.text = "Spending in $selectedPeriod"
    }

    private fun filterByPeriod(expenses: List<Transaction>): List<Transaction> {
        val calendar = Calendar.getInstance()
        val month = calendar.get(Calendar.MONTH)
        val year = calendar.get(Calendar.YEAR)

        return when (selectedPeriod) {
            "This Month" -> expenses.filter { transaction ->
                Calendar.getInstance().apply { timeInMillis = transaction.date }.let { cal ->
                    cal.get(Calendar.MONTH) == month && cal.get(Calendar.YEAR) == year
                }
            }
            "Last Month" -> {
                calendar.add(Calendar.MONTH, -1)
                val lastMonth = calendar.get(Calendar.MONTH)
                val lastYear = calendar.get(Calendar.YEAR)
                expenses.filter { transaction ->
                    Calendar.getInstance().apply { timeInMillis = transaction.date }.let { cal ->
                        cal.get(Calendar.MONTH) == lastMonth && cal.get(Calendar.YEAR) == lastYear
                    }
                }
            }
            "This Year" -> expenses.filter { transaction ->
                Calendar.getInstance().apply { timeInMillis = transaction.date }.get(Calendar.YEAR) == year
            }
            else -> expenses
        }
    }

    override fun onResume() {
        super.onResume()
        updateCategoryInsights()
    }

    data class CategoryTotal(val category: String, val amount: Double)

    class CategoryAdapter(
        private val categories: List<CategoryTotal>,
        private val currency: String
    ) : RecyclerView.Adapter<CategoryAdapter.CategoryViewHolder>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CategoryViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_category, parent, false)
            return CategoryViewHolder(view)
        }

        override fun onBindViewHolder(holder: CategoryViewHolder, position: Int) {
            holder.bind(categories[position])
        }

        override fun getItemCount() = categories.size

        inner class CategoryViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val categoryText: TextView = itemView.findViewById(R.id.tv_category_name)
            private val amountText: TextView = itemView.findViewById(R.id.tv_category_amount)

            fun bind(category: CategoryTotal) {
                categoryText.text = category.category
                amountText.text = "$currency${String.format("%.2f", category.amount)}"
            }
        }
    }
}