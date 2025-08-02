package com.example.spendbloom

import android.app.DatePickerDialog
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import java.text.SimpleDateFormat
import java.util.*

class SpendFragment : Fragment() {

    private lateinit var sharedPrefManager: SharedPrefManager
    private lateinit var entriesAdapter: EntriesAdapter
    private lateinit var viewModel: TransactionViewModel
    private val entries = mutableListOf<Transaction>()
    private var selectedDate = Calendar.getInstance().timeInMillis
    private var isEditing = false
    private var currentEntryId = ""

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_spend, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        sharedPrefManager = SharedPrefManager(requireContext())
        viewModel = ViewModelProvider(requireActivity())[TransactionViewModel::class.java]

        val recyclerView = view.findViewById<RecyclerView>(R.id.entries_recycler_view)
        entriesAdapter = EntriesAdapter(entries,
            onEditClick = { transaction ->
                showAddEntryUI(transaction)
            }
        )
        recyclerView.layoutManager = LinearLayoutManager(requireContext())
        recyclerView.adapter = entriesAdapter

        val itemTouchHelper = ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT) {
            override fun onMove(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder) = false
            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                val position = viewHolder.adapterPosition
                val transaction = entries[position]
                sharedPrefManager.deleteTransaction(transaction.id)
                loadEntries()
            }
        })
        itemTouchHelper.attachToRecyclerView(recyclerView)

        val addButton = view.findViewById<FloatingActionButton>(R.id.fab_add_entry)
        addButton.setOnClickListener {
            showAddEntryUI()
        }

        val addEntryLayout = view.findViewById<LinearLayout>(R.id.add_entry_layout)
        val saveButton = view.findViewById<Button>(R.id.btn_save_entry)
        val cancelButton = view.findViewById<Button>(R.id.btn_cancel_entry)
        val typeSwitch = view.findViewById<Switch>(R.id.switch_entry_type)
        val dateButton = view.findViewById<Button>(R.id.btn_pick_date)

        dateButton.setOnClickListener {
            showDatePicker(dateButton)
        }

        dateButton.text = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Calendar.getInstance().time)

        saveButton.setOnClickListener {
            saveEntry()
            addEntryLayout.visibility = View.GONE
        }

        cancelButton.setOnClickListener {
            addEntryLayout.visibility = View.GONE
            resetForm()
        }

        // Observe ViewModel for import events
        viewModel.dataImported.observe(viewLifecycleOwner) { imported ->
            if (imported == true) {
                loadEntries()
                viewModel.resetImportFlag()
                Log.i("SpendFragment", "Reloaded transactions due to import")
            }
        }

        loadEntries()
    }

    private fun showAddEntryUI(transaction: Transaction? = null) {
        val addEntryLayout = view?.findViewById<LinearLayout>(R.id.add_entry_layout)
        addEntryLayout?.visibility = View.VISIBLE

        if (transaction != null) {
            view?.findViewById<EditText>(R.id.et_entry_name)?.setText(transaction.title)
            view?.findViewById<EditText>(R.id.et_entry_amount)?.setText(transaction.amount.toString())
            view?.findViewById<EditText>(R.id.et_entry_category)?.setText(transaction.category)
            val dateButton = view?.findViewById<Button>(R.id.btn_pick_date)
            val calendar = Calendar.getInstance().apply { timeInMillis = transaction.date }
            dateButton?.text = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(calendar.time)
            selectedDate = transaction.date
            view?.findViewById<Switch>(R.id.switch_entry_type)?.isChecked = !transaction.isExpense
            isEditing = true
            currentEntryId = transaction.id
        } else {
            resetForm()
        }
    }

    private fun resetForm() {
        view?.findViewById<EditText>(R.id.et_entry_name)?.text?.clear()
        view?.findViewById<EditText>(R.id.et_entry_amount)?.text?.clear()
        view?.findViewById<EditText>(R.id.et_entry_category)?.text?.clear()
        val calendar = Calendar.getInstance()
        selectedDate = calendar.timeInMillis
        view?.findViewById<Button>(R.id.btn_pick_date)?.text =
            SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(calendar.time)
        view?.findViewById<Switch>(R.id.switch_entry_type)?.isChecked = false
        isEditing = false
        currentEntryId = ""
    }

    private fun showDatePicker(dateButton: Button) {
        val calendar = Calendar.getInstance().apply { timeInMillis = selectedDate }
        DatePickerDialog(
            requireContext(),
            { _, year, month, day ->
                calendar.set(year, month, day)
                selectedDate = calendar.timeInMillis
                dateButton.text = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(calendar.time)
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    private fun saveEntry() {
        val nameEditText = view?.findViewById<EditText>(R.id.et_entry_name)
        val amountEditText = view?.findViewById<EditText>(R.id.et_entry_amount)
        val categoryEditText = view?.findViewById<EditText>(R.id.et_entry_category)
        val typeSwitch = view?.findViewById<Switch>(R.id.switch_entry_type)

        val name = nameEditText?.text.toString().trim()
        val amountText = amountEditText?.text.toString().trim()
        val category = categoryEditText?.text.toString().trim()
        val isIncome = typeSwitch?.isChecked ?: false

        if (name.isEmpty() || amountText.isEmpty() || category.isEmpty()) {
            val toast = Toast.makeText(requireContext(), "Please fill all fields", Toast.LENGTH_SHORT)
            toast.view?.backgroundTintList = ContextCompat.getColorStateList(requireContext(), R.color.crimson_red)
            toast.show()
            return
        }

        val amount = try {
            amountText.toDouble()
        } catch (e: NumberFormatException) {
            val toast = Toast.makeText(requireContext(), "Invalid amount", Toast.LENGTH_SHORT)
            toast.view?.backgroundTintList = ContextCompat.getColorStateList(requireContext(), R.color.crimson_red)
            toast.show()
            return
        }

        // Check budget limit for expenses
        if (!isIncome && !isEditing) {
            val budget = sharedPrefManager.getMonthlyBudget()
            val currentMonth = Calendar.getInstance().get(Calendar.MONTH)
            val currentYear = Calendar.getInstance().get(Calendar.YEAR)
            val currentExpenses = sharedPrefManager.getTransactions()
                .filter {
                    it.isExpense &&
                            Calendar.getInstance().apply { timeInMillis = it.date }.let { cal ->
                                cal.get(Calendar.MONTH) == currentMonth && cal.get(Calendar.YEAR) == currentYear
                            }
                }
                .sumByDouble { it.amount }

            if (budget > 0 && (currentExpenses + amount) > budget) {
                val toast = Toast.makeText(requireContext(), "Cannot add expense: Budget limit exceeded", Toast.LENGTH_SHORT)
                toast.view?.backgroundTintList = ContextCompat.getColorStateList(requireContext(), R.color.crimson_red)
                toast.show()
                return
            }
        }

        val transaction = Transaction(
            id = if (isEditing) currentEntryId else UUID.randomUUID().toString(),
            title = name,
            amount = amount,
            category = category,
            date = selectedDate,
            isExpense = !isIncome
        )

        sharedPrefManager.saveTransaction(transaction)
        resetForm()
        loadEntries()
        view?.findViewById<LinearLayout>(R.id.add_entry_layout)?.visibility = View.GONE
    }

    private fun loadEntries() {
        entries.clear()
        val transactions = sharedPrefManager.getTransactions()
        Log.i("SpendFragment", "Loaded ${transactions.size} transactions")
        entries.addAll(transactions)
        entriesAdapter.notifyDataSetChanged()
    }

    override fun onResume() {
        super.onResume()
        loadEntries()
    }
}

class EntriesAdapter(
    private val entries: List<Transaction>,
    private val onEditClick: (Transaction) -> Unit
) : RecyclerView.Adapter<EntriesAdapter.EntryViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): EntryViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_entry, parent, false)
        return EntryViewHolder(view)
    }

    override fun onBindViewHolder(holder: EntryViewHolder, position: Int) {
        holder.bind(entries[position])
    }

    override fun getItemCount() = entries.size

    inner class EntryViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val nameText: TextView = itemView.findViewById(R.id.tv_entry_name)
        private val amountText: TextView = itemView.findViewById(R.id.tv_entry_amount)
        private val categoryText: TextView = itemView.findViewById(R.id.tv_entry_category)
        private val dateText: TextView = itemView.findViewById(R.id.tv_entry_date)
        private val editButton: ImageButton = itemView.findViewById(R.id.btn_edit_entry)

        fun bind(transaction: Transaction) {
            nameText.text = transaction.title
            val prefix = if (transaction.isExpense) "-" else "+"
            amountText.text = "$prefix${transaction.amount}"
            amountText.setTextColor(
                if (transaction.isExpense)
                    itemView.context.getColor(R.color.crimson_red)
                else
                    itemView.context.getColor(R.color.golden_yellow)
            )
            categoryText.text = transaction.category
            dateText.text = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(transaction.date))
            editButton.setOnClickListener { onEditClick(transaction) }
        }
    }
}