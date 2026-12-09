package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.dao.ExpenseCategoryAggregate
import com.example.data.local.entity.AccountTransactionEntity
import com.example.data.local.entity.DefaultExpenseCategories
import com.example.data.local.entity.DefaultFinancialAccounts
import com.example.data.local.entity.ExpenseCategoryEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.FinancialLedgerEntryEntity
import com.example.data.local.model.AccountTxDirection
import com.example.data.local.model.AccountTxSourceType
import com.example.data.local.model.ExpenseCategory
import com.example.data.local.model.FinancialDirection
import com.example.data.local.model.FinancialTransactionType
import com.example.data.local.model.PaymentMethod
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class ExpenseRepository(private val db: NaaKiranaDatabase) {
    private val expenseDao = db.expenseDao()
    private val categoryDao = db.expenseCategoryDao()
    private val accountDao = db.financialAccountDao()
    private val accountTxDao = db.accountTransactionDao()
    private val financialLedgerDao = db.financialLedgerDao()

    fun observeActiveCategories(): Flow<List<ExpenseCategoryEntity>> =
        categoryDao.observeActiveCategories()

    fun observeAllCategories(): Flow<List<ExpenseCategoryEntity>> =
        categoryDao.observeAllCategories()

    fun observeAllExpenses(): Flow<List<ExpenseEntity>> =
        expenseDao.observeAllExpenses()

    fun observeActiveExpensesInRange(startMillis: Long, endMillis: Long): Flow<List<ExpenseEntity>> =
        expenseDao.observeActiveExpensesInRange(startMillis, endMillis)

    fun observeTotalExpensesInRange(startMillis: Long, endMillis: Long): Flow<Long> =
        expenseDao.observeTotalExpensesInRange(startMillis, endMillis)

    fun observeExpensesByCategoryInRange(startMillis: Long, endMillis: Long): Flow<List<ExpenseCategoryAggregate>> =
        expenseDao.observeExpensesByCategoryInRange(startMillis, endMillis)

    suspend fun getExpenseById(id: String): ExpenseEntity? =
        expenseDao.getExpenseById(id)

    suspend fun recordExpense(
        title: String,
        categoryId: String,
        amountPaise: Long,
        accountId: String,
        paymentMethod: PaymentMethod,
        referenceNumber: String = "",
        receiptImageUri: String = "",
        notes: String = "",
        expenseTimestamp: Long = System.currentTimeMillis(),
        idempotencyKey: String = UUID.randomUUID().toString(),
    ): OperationResult<ExpenseEntity> {
        if (title.isBlank()) return OperationResult.Error(FailureReason.EmptyName)
        if (amountPaise <= 0L) return OperationResult.Error(FailureReason.InvalidAmount)

        return try {
            val saved = db.withTransaction {
                insertExpenseInternal(
                    title = title,
                    categoryId = categoryId,
                    amountPaise = amountPaise,
                    accountId = accountId,
                    paymentMethod = paymentMethod,
                    referenceNumber = referenceNumber,
                    receiptImageUri = receiptImageUri,
                    notes = notes,
                    expenseTimestamp = expenseTimestamp,
                    idempotencyKey = idempotencyKey,
                )
            }
            OperationResult.Success(saved)
        } catch (e: IllegalStateException) {
            if (e.message == "DUPLICATE_SUBMISSION") {
                OperationResult.Error(FailureReason.DuplicateSubmission)
            } else {
                OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
            }
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
        }
    }

    suspend fun editExpenseSafely(
        originalExpenseId: String,
        title: String,
        categoryId: String,
        amountPaise: Long,
        accountId: String,
        paymentMethod: PaymentMethod,
        referenceNumber: String = "",
        receiptImageUri: String = "",
        notes: String = "",
        expenseTimestamp: Long = System.currentTimeMillis(),
    ): OperationResult<ExpenseEntity> {
        if (title.isBlank()) return OperationResult.Error(FailureReason.EmptyName)
        if (amountPaise <= 0L) return OperationResult.Error(FailureReason.InvalidAmount)

        return try {
            val replacement = db.withTransaction {
                val orig = expenseDao.getExpenseById(originalExpenseId)
                    ?: throw IllegalStateException("EXPENSE_NOT_FOUND")
                if (orig.isReversed) throw IllegalStateException("ALREADY_REVERSED")

                val replacementIdempotency = UUID.randomUUID().toString()
                val newExpense = insertExpenseInternal(
                    title = title,
                    categoryId = categoryId,
                    amountPaise = amountPaise,
                    accountId = accountId,
                    paymentMethod = paymentMethod,
                    referenceNumber = referenceNumber,
                    receiptImageUri = receiptImageUri,
                    notes = notes,
                    expenseTimestamp = expenseTimestamp,
                    idempotencyKey = replacementIdempotency,
                )

                reverseExpenseInternal(orig, replacedById = newExpense.id, reason = "Edited -> ${newExpense.title}")
                newExpense
            }
            OperationResult.Success(replacement)
        } catch (e: IllegalStateException) {
            when (e.message) {
                "EXPENSE_NOT_FOUND" -> OperationResult.Error(FailureReason.ExpenseNotFound)
                "ALREADY_REVERSED" -> OperationResult.Error(FailureReason.AlreadyReversed)
                else -> OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
            }
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
        }
    }

    suspend fun reverseExpense(
        expenseId: String,
        reason: String = "Deleted",
    ): OperationResult<Unit> {
        return try {
            db.withTransaction {
                val orig = expenseDao.getExpenseById(expenseId)
                    ?: throw IllegalStateException("EXPENSE_NOT_FOUND")
                if (orig.isReversed) throw IllegalStateException("ALREADY_REVERSED")
                reverseExpenseInternal(orig, replacedById = null, reason = reason)
            }
            OperationResult.Success(Unit)
        } catch (e: IllegalStateException) {
            when (e.message) {
                "EXPENSE_NOT_FOUND" -> OperationResult.Error(FailureReason.ExpenseNotFound)
                "ALREADY_REVERSED" -> OperationResult.Error(FailureReason.AlreadyReversed)
                else -> OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
            }
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
        }
    }

    private suspend fun insertExpenseInternal(
        title: String,
        categoryId: String,
        amountPaise: Long,
        accountId: String,
        paymentMethod: PaymentMethod,
        referenceNumber: String,
        receiptImageUri: String,
        notes: String,
        expenseTimestamp: Long,
        idempotencyKey: String,
    ): ExpenseEntity {
        if (expenseDao.findByIdempotencyKey(idempotencyKey) != null) {
            throw IllegalStateException("DUPLICATE_SUBMISSION")
        }
        val category = categoryDao.getCategoryById(categoryId)
            ?: DefaultExpenseCategories.seedList.last()
        val effectiveMethod = if (paymentMethod == PaymentMethod.NONE) PaymentMethod.CASH else paymentMethod
        val resolvedAccountId = accountDao.getAccountById(accountId)?.id
            ?: DefaultFinancialAccounts.accountIdForPaymentMethod(effectiveMethod)

        val now = System.currentTimeMillis()
        val expenseId = UUID.randomUUID().toString()
        val expense = ExpenseEntity(
            id = expenseId,
            title = title.trim(),
            category = category.legacyCategory,
            categoryId = category.id,
            categoryNameSnapshot = category.englishName,
            amountPaise = amountPaise,
            paymentMethod = effectiveMethod,
            accountId = resolvedAccountId,
            referenceNumber = referenceNumber.trim(),
            receiptImageUri = receiptImageUri.trim(),
            notes = notes.trim(),
            idempotencyKey = idempotencyKey,
            expenseTimestamp = expenseTimestamp,
            createdAt = now,
            updatedAt = now,
        )
        expenseDao.insertExpense(expense)

        accountTxDao.insertTransaction(
            AccountTransactionEntity(
                accountId = resolvedAccountId,
                direction = AccountTxDirection.OUTFLOW,
                amountPaise = amountPaise,
                sourceType = AccountTxSourceType.EXPENSE,
                sourceId = expenseId,
                description = "${expense.title} (${category.englishName})",
                referenceNumber = referenceNumber.trim(),
                idempotencyKey = "atx_exp_$expenseId",
                timestamp = expenseTimestamp,
                createdAt = now,
            )
        )

        financialLedgerDao.insertEntry(
            FinancialLedgerEntryEntity(
                transactionType = FinancialTransactionType.EXPENSE,
                sourceId = expenseId,
                direction = FinancialDirection.DEBIT,
                amountPaise = amountPaise,
                paymentMethod = effectiveMethod,
                accountId = resolvedAccountId,
                description = expense.title,
                idempotencyKey = "fl_exp_$expenseId",
                timestamp = expenseTimestamp,
                createdAt = now,
            )
        )
        return expense
    }

    private suspend fun reverseExpenseInternal(
        orig: ExpenseEntity,
        replacedById: String?,
        reason: String,
    ) {
        val now = System.currentTimeMillis()
        val revId = UUID.randomUUID().toString()
        expenseDao.updateExpense(
            orig.copy(
                isReversed = true,
                replacedByExpenseId = replacedById,
                updatedAt = now,
            )
        )
        expenseDao.insertExpense(
            orig.copy(
                id = revId,
                title = "$reason: ${orig.title}",
                isReversed = true,
                reversalOfExpenseId = orig.id,
                replacedByExpenseId = null,
                idempotencyKey = "rev_exp_${orig.id}",
                expenseTimestamp = now,
                createdAt = now,
                updatedAt = now,
            )
        )

        accountTxDao.insertTransaction(
            AccountTransactionEntity(
                accountId = orig.accountId,
                direction = AccountTxDirection.INFLOW,
                amountPaise = orig.amountPaise,
                sourceType = AccountTxSourceType.REVERSAL,
                sourceId = revId,
                description = "$reason: ${orig.title}",
                isReversed = true,
                idempotencyKey = "atx_rev_exp_${orig.id}",
                timestamp = now,
                createdAt = now,
            )
        )

        financialLedgerDao.insertEntry(
            FinancialLedgerEntryEntity(
                transactionType = FinancialTransactionType.REVERSAL,
                sourceId = revId,
                direction = FinancialDirection.CREDIT,
                amountPaise = orig.amountPaise,
                paymentMethod = orig.paymentMethod,
                accountId = orig.accountId,
                description = "$reason: ${orig.title}",
                isReversal = true,
                reversedEntryId = orig.id,
                idempotencyKey = "fl_rev_exp_${orig.id}",
                timestamp = now,
                createdAt = now,
            )
        )
    }

    suspend fun addExpenseCategory(
        englishName: String,
        teluguName: String,
    ): OperationResult<ExpenseCategoryEntity> {
        if (englishName.isBlank() && teluguName.isBlank()) {
            return OperationResult.Error(FailureReason.EmptyName)
        }
        val en = englishName.trim().ifBlank { teluguName.trim() }
        val te = teluguName.trim().ifBlank { en }
        val now = System.currentTimeMillis()
        val sort = categoryDao.getMaxSortOrder() + 1
        val cat = ExpenseCategoryEntity(
            id = "exp_cat_${UUID.randomUUID().toString().take(8)}",
            englishName = en,
            teluguName = te,
            legacyCategory = ExpenseCategory.OTHER,
            isDefault = false,
            sortOrder = sort,
            isActive = true,
            createdAt = now,
            updatedAt = now,
        )
        categoryDao.insertCategory(cat)
        return OperationResult.Success(cat)
    }

    suspend fun updateExpenseCategory(
        categoryId: String,
        englishName: String,
        teluguName: String,
        isActive: Boolean = true,
    ): OperationResult<ExpenseCategoryEntity> {
        if (englishName.isBlank() && teluguName.isBlank()) {
            return OperationResult.Error(FailureReason.EmptyName)
        }
        val existing = categoryDao.getCategoryById(categoryId)
            ?: return OperationResult.Error(FailureReason.EntryNotFound)
        val en = englishName.trim().ifBlank { teluguName.trim() }
        val te = teluguName.trim().ifBlank { en }
        val updated = existing.copy(
            englishName = en,
            teluguName = te,
            isActive = isActive,
            updatedAt = System.currentTimeMillis(),
        )
        categoryDao.updateCategory(updated)
        return OperationResult.Success(updated)
    }

    fun observeCategoriesWithUsageCount(): Flow<List<com.example.data.local.dao.ExpenseCategoryWithCount>> =
        categoryDao.observeCategoriesWithUsageCount()

    suspend fun getCategoryUsageCount(categoryId: String): Int =
        categoryDao.countAllExpensesUsingCategory(categoryId)

    suspend fun deleteCustomCategory(categoryId: String): OperationResult<Unit> {
        val existing = categoryDao.getCategoryById(categoryId)
            ?: return OperationResult.Error(FailureReason.EntryNotFound)
        if (existing.isDefault) return OperationResult.Error(FailureReason.DefaultCategoryProtected)
        if (categoryDao.countAllExpensesUsingCategory(categoryId) > 0) {
            return OperationResult.Error(FailureReason.CategoryInUse)
        }
        categoryDao.deleteCustomCategory(categoryId)
        return OperationResult.Success(Unit)
    }

    /**
     * Soft-deactivates a custom expense category so it is hidden from new expense forms
     * while preserving all historical expense records and category reporting.
     */
    suspend fun deactivateCategory(categoryId: String): OperationResult<Unit> {
        val existing = categoryDao.getCategoryById(categoryId)
            ?: return OperationResult.Error(FailureReason.EntryNotFound)
        if (existing.isDefault) return OperationResult.Error(FailureReason.DefaultCategoryProtected)
        categoryDao.updateCategory(existing.copy(isActive = false, updatedAt = System.currentTimeMillis()))
        return OperationResult.Success(Unit)
    }

    suspend fun reactivateCategory(categoryId: String): OperationResult<Unit> {
        val existing = categoryDao.getCategoryById(categoryId)
            ?: return OperationResult.Error(FailureReason.EntryNotFound)
        categoryDao.updateCategory(existing.copy(isActive = true, updatedAt = System.currentTimeMillis()))
        return OperationResult.Success(Unit)
    }

    /**
     * Explicitly reassigns active expenses to a validated active target category inside a transaction.
     * If historical/reversed expenses still reference the source category, soft-deactivates instead of
     * physically deleting so historical audit trails stay completely intact.
     */
    suspend fun reassignAndDeleteCategory(
        fromCategoryId: String,
        toCategoryId: String,
        deleteSourceAfter: Boolean = true,
    ): OperationResult<Int> {
        if (fromCategoryId == toCategoryId) {
            return OperationResult.Error(FailureReason.CannotReassignToSameCategory)
        }
        return try {
            val moved = db.withTransaction {
                val source = categoryDao.getCategoryById(fromCategoryId)
                    ?: throw IllegalStateException("ENTRY_NOT_FOUND")
                if (source.isDefault) throw IllegalStateException("DEFAULT_PROTECTED")
                val target = categoryDao.getCategoryById(toCategoryId)
                    ?: throw IllegalStateException("ENTRY_NOT_FOUND")
                if (!target.isActive) throw IllegalStateException("TARGET_INACTIVE")

                val now = System.currentTimeMillis()
                val count = categoryDao.reassignActiveExpensesCategory(
                    fromCategoryId = fromCategoryId,
                    toCategoryId = toCategoryId,
                    toCategoryName = target.englishName,
                    updatedAt = now,
                )
                val remainingHistorical = categoryDao.countAllExpensesUsingCategory(fromCategoryId)
                if (deleteSourceAfter && remainingHistorical == 0) {
                    categoryDao.deleteCustomCategory(fromCategoryId)
                } else {
                    categoryDao.updateCategory(source.copy(isActive = false, updatedAt = now))
                }
                count
            }
            OperationResult.Success(moved)
        } catch (e: IllegalStateException) {
            when (e.message) {
                "ENTRY_NOT_FOUND" -> OperationResult.Error(FailureReason.EntryNotFound)
                "DEFAULT_PROTECTED" -> OperationResult.Error(FailureReason.DefaultCategoryProtected)
                "TARGET_INACTIVE" -> OperationResult.Error(FailureReason.TargetCategoryInactive)
                else -> OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
            }
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
        }
    }
}
