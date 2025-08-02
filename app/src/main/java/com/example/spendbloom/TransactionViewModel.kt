package com.example.spendbloom

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel

class TransactionViewModel : ViewModel() {
    private val _dataImported = MutableLiveData<Boolean>()
    val dataImported: LiveData<Boolean> get() = _dataImported

    fun notifyDataImported() {
        _dataImported.value = true
    }

    fun resetImportFlag() {
        _dataImported.value = false
    }
}