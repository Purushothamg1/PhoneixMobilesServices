package com.phoenix.invoice.ui.viewmodel

import android.content.Context
import androidx.lifecycle.*
import com.phoenix.invoice.PhoenixApp
import com.phoenix.invoice.data.db.entities.*
import com.phoenix.invoice.data.repository.InvoiceRepository
import com.phoenix.invoice.pdf.PdfGenerator
import com.phoenix.invoice.utils.formatRupee
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

// ── Draft item (mutable, not a Room entity until saved) ───────────────────────

data class DraftItem(
    val id: String              = UUID.randomUUID().toString(),
    val name: String            = "",
    val quantity: Double        = 1.0,
    val unitPrice: Double       = 0.0,
    val discountPct: Double     = 0.0,
    val taxPct: Double          = 18.0
) {
    val subtotal: Double       get() = quantity * unitPrice
    val discountAmount: Double get() = subtotal * discountPct / 100.0
    val taxableAmount: Double  get() = subtotal - discountAmount
    val taxAmount: Double      get() = taxableAmount * taxPct / 100.0
    val lineTotal: Double      get() = taxableAmount + taxAmount
    val isValid: Boolean       get() = name.isNotBlank() && unitPrice > 0.0

    fun toEntity(invoiceId: Long, idx: Int) = InvoiceItem(
        invoiceId   = invoiceId,
        name        = name,
        quantity    = quantity,
        unitPrice   = unitPrice,
        discountPct = discountPct,
        taxPct      = taxPct,
        sortOrder   = idx
    )
}

data class InvoiceFormState(
    // Customer
    val customerName: String    = "",
    val customerPhone: String   = "",
    val customerAddress: String = "",
    val customerGstin: String   = "",
    val customerId: Long?       = null,
    // Invoice meta
    val invoiceNumber: String   = "",
    val invoiceDate: String     = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date()),
    val dueDate: String         = "",
    val notes: String           = "",
    val amountPaid: String      = "",
    // Template
    val template: Int           = 0,
    // Items
    val items: List<DraftItem>  = listOf(DraftItem()),
    // UI
    val isSaving: Boolean       = false,
    val savedInvoiceId: Long?   = null,
    val error: String?          = null
) {
    val subtotal: Double     get() = items.sumOf { it.subtotal }
    val totalDiscount: Double get() = items.sumOf { it.discountAmount }
    val totalTax: Double     get() = items.sumOf { it.taxAmount }
    val grandTotal: Double   get() = items.sumOf { it.lineTotal }
    val balanceDue: Double   get() = (grandTotal - (amountPaid.toDoubleOrNull() ?: 0.0)).coerceAtLeast(0.0)
    val validItems: List<DraftItem> get() = items.filter { it.isValid }
}

class InvoiceViewModel(
    private val repo: InvoiceRepository
) : ViewModel() {

    private val _form = MutableStateFlow(InvoiceFormState())
    val form: StateFlow<InvoiceFormState> = _form.asStateFlow()

    val company = repo.observeCompany().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch {
            val company = repo.getCompany()
            val nextNum = repo.nextInvoiceNumber(
                company.invoicePrefix.ifEmpty { "PHX" }
            )
            _form.update { it.copy(
                invoiceNumber = nextNum,
                items         = listOf(DraftItem(taxPct = company.defaultTax))
            )}
        }
    }

    // ── Load existing invoice for editing ─────────────────────────────────

    fun loadInvoice(id: Long) = viewModelScope.launch {
        val inv   = repo.getInvoice(id) ?: return@launch
        val items = repo.getInvoiceItems(id)
        val sdf   = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        _form.update { _ ->
            InvoiceFormState(
                customerName    = inv.customerName,
                customerPhone   = inv.customerPhone,
                customerAddress = inv.customerAddress,
                customerGstin   = inv.customerGstin,
                customerId      = inv.customerId,
                invoiceNumber   = inv.invoiceNumber,
                invoiceDate     = sdf.format(Date(inv.invoiceDate)),
                dueDate         = inv.dueDate?.let { sdf.format(Date(it)) } ?: "",
                notes           = inv.notes,
                amountPaid      = if (inv.amountPaid > 0) inv.amountPaid.toString() else "",
                template        = inv.template,
                items           = items.map { entity ->
                    DraftItem(
                        name        = entity.name,
                        quantity    = entity.quantity,
                        unitPrice   = entity.unitPrice,
                        discountPct = entity.discountPct,
                        taxPct      = entity.taxPct
                    )
                }.ifEmpty { listOf(DraftItem()) }
            )
        }
    }

    // ── Form field setters ────────────────────────────────────────────────

    fun setCustomerName(v: String)    = _form.update { it.copy(customerName = v) }
    fun setCustomerPhone(v: String)   = _form.update { it.copy(customerPhone = v) }
    fun setCustomerAddress(v: String) = _form.update { it.copy(customerAddress = v) }
    fun setCustomerGstin(v: String)   = _form.update { it.copy(customerGstin = v) }
    fun setInvoiceNumber(v: String)   = _form.update { it.copy(invoiceNumber = v) }
    fun setInvoiceDate(v: String)     = _form.update { it.copy(invoiceDate = v) }
    fun setDueDate(v: String)         = _form.update { it.copy(dueDate = v) }
    fun setNotes(v: String)           = _form.update { it.copy(notes = v) }
    fun setAmountPaid(v: String)      = _form.update { it.copy(amountPaid = v) }
    fun setTemplate(v: Int)           = _form.update { it.copy(template = v) }

    fun applyCustomer(c: Customer) = _form.update { it.copy(
        customerId      = c.id,
        customerName    = c.name,
        customerPhone   = c.phone,
        customerAddress = c.address,
        customerGstin   = c.gstin
    )}

    // ── Items ─────────────────────────────────────────────────────────────

    fun addItem() = _form.update {
        val tax = company.value?.defaultTax ?: 18.0
        it.copy(items = it.items + DraftItem(taxPct = tax))
    }

    fun removeItem(id: String) = _form.update { state ->
        val updated = state.items.filter { it.id != id }
        state.copy(items = if (updated.isEmpty()) listOf(DraftItem()) else updated)
    }

    fun updateItem(id: String, block: DraftItem.() -> DraftItem) = _form.update { state ->
        state.copy(items = state.items.map { if (it.id == id) it.block() else it })
    }

    // ── Autocomplete ──────────────────────────────────────────────────────

    suspend fun suggestItems(q: String): List<String> = repo.suggestItemNames(q)
    suspend fun searchCustomers(q: String): List<Customer> = repo.searchCustomers(q)

    // ── Save ──────────────────────────────────────────────────────────────

    fun saveInvoice(editId: Long? = null) = viewModelScope.launch {
        val state = _form.value
        if (state.customerName.isBlank()) {
            _form.update { it.copy(error = "Customer name is required") }
            return@launch
        }
        if (state.validItems.isEmpty()) {
            _form.update { it.copy(error = "Add at least one item with a name and price") }
            return@launch
        }

        _form.update { it.copy(isSaving = true, error = null) }

        val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        val invoiceDate = try { sdf.parse(state.invoiceDate)?.time ?: System.currentTimeMillis() }
                         catch (_: Exception) { System.currentTimeMillis() }
        val dueDate     = try { if (state.dueDate.isNotBlank()) sdf.parse(state.dueDate)?.time else null }
                         catch (_: Exception) { null }

        val paid = state.amountPaid.toDoubleOrNull() ?: 0.0
        val invoice = Invoice(
            id              = editId ?: 0L,
            invoiceNumber   = state.invoiceNumber,
            customerId      = state.customerId,
            customerName    = state.customerName,
            customerPhone   = state.customerPhone,
            customerAddress = state.customerAddress,
            customerGstin   = state.customerGstin,
            invoiceDate     = invoiceDate,
            dueDate         = dueDate,
            notes           = state.notes,
            template        = state.template,
            amountPaid      = paid
        )
        val entities = state.validItems.mapIndexed { i, d ->
            d.toEntity(0L, i)
        }
        val savedId = repo.saveInvoice(invoice, entities)

        // Auto-save customer if they gave a phone number
        if (state.customerPhone.isNotBlank() && state.customerId == null) {
            repo.saveCustomer(Customer(
                name    = state.customerName,
                phone   = state.customerPhone,
                address = state.customerAddress,
                gstin   = state.customerGstin
            ))
        }

        _form.update { it.copy(isSaving = false, savedInvoiceId = savedId) }
    }

    // ── PDF generation ────────────────────────────────────────────────────

    fun generatePdf(context: Context, invoiceId: Long, onDone: (String?) -> Unit) =
        viewModelScope.launch {
            val inv   = repo.getInvoice(invoiceId) ?: return@launch onDone(null)
            val items = repo.getInvoiceItems(invoiceId)
            val co    = repo.getCompany()
            val path  = PdfGenerator.generate(context, co, inv, items)
            if (path != null) repo.updatePdfPath(invoiceId, path)
            onDone(path)
        }

    fun clearSaved() = _form.update { it.copy(savedInvoiceId = null) }
    fun clearError()  = _form.update { it.copy(error = null) }
}

class InvoiceViewModelFactory(private val repo: InvoiceRepository) :
    ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        InvoiceViewModel(repo) as T
}
