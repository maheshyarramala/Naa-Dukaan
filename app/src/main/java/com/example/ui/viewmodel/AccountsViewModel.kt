package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.LocaleHelper
import com.example.data.local.dao.AccountCashFlowAggregate
import com.example.data.local.entity.AccountTransactionEntity
import com.example.data.local.entity.AccountWithBalance
import com.example.data.local.entity.FinancialAccountEntity
import com.example.data.local.model.FinancialAccountType
import com.example.data.repository.AccountsRepository
import com.example.data.repository.OperationResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AccountsUiState(
    val accounts: List<AccountWithBalance> = emptyList(),
    val todayFlows: Map<String, AccountCashFlowAggregate> = emptyMap(),
    val recentTransactions: List<AccountTransactionEntity> = emptyList(),
    val totalBalancePaise: Long = 0L,
)

class AccountsViewModel(
    private val accountsRepository: AccountsRepository,
) : ViewModel() {

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting

    private val todayStart = LocaleHelper.startOfTodayMillis()
    private val todayEnd = Long.MAX_VALUE / 2

    val uiState: StateFlow<AccountsUiState> = combine(
        accountsRepository.observeActiveAccountsWithBalance(),
        accountsRepository.observeOperatingCashFlowByAccountInRange(todayStart, todayEnd),
        accountsRepository.observeTransactionsInRange(0L, todayEnd),
    ) { accounts, todayFlows, allTx ->
        AccountsUiState(
            accounts = accounts,
            todayFlows = todayFlows.associateBy { it.accountId },
            recentTransactions = allTx.take(40),
            totalBalancePaise = accounts.sumOf { it.currentBalancePaise },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AccountsUiState())

    fun observeAccount(accountId: String): Flow<AccountWithBalance?> =
        accountsRepository.observeAccountWithBalance(accountId)

    fun observeTransactionsForAccount(accountId: String): Flow<List<AccountTransactionEntity>> =
        accountsRepository.observeTransactionsForAccount(accountId)

    fun addAccount(
        name: String,
        teluguName: String,
        type: FinancialAccountType,
        bankName: String,
        last4: String,
        openingBalancePaise: Long,
        onResult: (OperationResult<FinancialAccountEntity>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                onResult(
                    accountsRepository.addBankOrCustomAccount(
                        name = name,
                        teluguName = teluguName,
                        type = type,
                        bankName = bankName,
                        accountNumberLast4 = last4,
                        openingBalancePaise = openingBalancePaise,
                    )
                )
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun updateAccount(
        accountId: String,
        name: String,
        teluguName: String,
        bankName: String,
        last4: String,
        openingBalancePaise: Long,
        onResult: (OperationResult<FinancialAccountEntity>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                onResult(
                    accountsRepository.updateAccountOpeningOrMetadata(
                        accountId = accountId,
                        name = name,
                        teluguName = teluguName,
                        bankName = bankName,
                        accountNumberLast4 = last4,
                        openingBalancePaise = openingBalancePaise,
                    )
                )
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun transfer(
        fromAccountId: String,
        toAccountId: String,
        amountPaise: Long,
        notes: String,
        referenceNumber: String,
        onResult: (OperationResult<Unit>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                onResult(
                    accountsRepository.transferBetweenAccounts(
                        fromAccountId = fromAccountId,
                        toAccountId = toAccountId,
                        amountPaise = amountPaise,
                        notes = notes,
                        referenceNumber = referenceNumber,
                    )
                )
            } finally {
                _isSubmitting.value = false
            }
        }
    }
}
