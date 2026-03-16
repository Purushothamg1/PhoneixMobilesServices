package com.phoenix.invoice.ui.screens

import android.app.DatePickerDialog
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.phoenix.invoice.PhoenixApp
import com.phoenix.invoice.data.db.entities.Customer
import com.phoenix.invoice.ui.components.*
import com.phoenix.invoice.ui.theme.*
import com.phoenix.invoice.ui.viewmodel.*
import com.phoenix.invoice.utils.*
import kotlinx.coroutines.launch
import java.util.*

@Composable
fun CreateInvoiceScreen(
    editInvoiceId: Long?,
    onBack: () -> Unit,
    onSaved: (Long) -> Unit
) {
    val ctx    = LocalContext.current
    val repo   = (ctx.applicationContext as PhoenixApp).repository
    val vm: InvoiceViewModel = viewModel(factory = InvoiceViewModelFactory(repo))
    val form   by vm.form.collectAsState()
    val scope  = rememberCoroutineScope()

    // Load for edit
    LaunchedEffect(editInvoiceId) {
        if (editInvoiceId != null) vm.loadInvoice(editInvoiceId)
    }

    // Navigate after save
    LaunchedEffect(form.savedInvoiceId) {
        form.savedInvoiceId?.let { id ->
            vm.clearSaved()
            onSaved(id)
        }
    }

    // Error snackbar
    val snackHost = remember { SnackbarHostState() }
    LaunchedEffect(form.error) {
        form.error?.let { snackHost.showSnackbar(it); vm.clearError() }
    }

    // Customer search state
    var showCustomerSearch by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            PhoenixTopBar(
                title  = if (editInvoiceId != null) "Edit Invoice" else "New Invoice",
                onBack = onBack,
                actions = {
                    if (form.isSaving) {
                        CircularProgressIndicator(
                            modifier    = Modifier.size(20.dp).padding(end = 16.dp),
                            color       = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        TextButton(onClick = { vm.saveInvoice(editInvoiceId) }) {
                            Text("Save", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                    }
                }
            )
        },
        snackbarHost   = { SnackbarHost(snackHost) },
        bottomBar = {
            // Bottom totals bar + action buttons
            Surface(shadowElevation = 8.dp, color = Color.White) {
                Column(modifier = Modifier.navigationBarsPadding().padding(16.dp)) {
                    // Mini totals
                    Row(
                        modifier             = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Subtotal", style = MaterialTheme.typography.bodySmall, color = OnSurfaceVar)
                        Text(form.subtotal.toRupee(), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    }
                    if (form.totalTax > 0) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Tax", style = MaterialTheme.typography.bodySmall, color = OnSurfaceVar)
                            Text(form.totalTax.toRupee(), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Divider(modifier = Modifier.padding(vertical = 6.dp), color = Divider)
                    Row(
                        modifier             = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Grand Total", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(form.grandTotal.toRupee(), fontWeight = FontWeight.Bold,
                            fontSize = 17.sp, color = PhoenixNavy)
                    }
                    Spacer(Modifier.height(10.dp))
                    PhoenixButton(
                        text     = if (editInvoiceId != null) "Update Invoice" else "Save Invoice",
                        onClick  = { vm.saveInvoice(editInvoiceId) },
                        modifier = Modifier.fillMaxWidth(),
                        icon     = Icons.Default.Check,
                        loading  = form.isSaving
                    )
                }
            }
        },
        containerColor = Background
    ) { padding ->
        LazyColumn(
            contentPadding      = PaddingValues(
                top    = padding.calculateTopPadding() + 12.dp,
                bottom = padding.calculateBottomPadding() + 16.dp,
                start  = 14.dp,
                end    = 14.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ── Customer Card ──────────────────────────────────────────
            item {
                SectionCard(title = "Customer", icon = Icons.Outlined.Person,
                    trailing = {
                        TextButton(onClick = { showCustomerSearch = true }) {
                            Icon(Icons.Default.Search, null, modifier = Modifier.size(16.dp), tint = PhoenixRed)
                            Spacer(Modifier.width(4.dp))
                            Text("Search", fontSize = 12.sp, color = PhoenixRed)
                        }
                    }
                ) {
                    PhoenixField(
                        value          = form.customerName,
                        onValueChange  = vm::setCustomerName,
                        label          = "Customer Name *",
                        leadingIcon    = Icons.Outlined.Person
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PhoenixField(
                            value         = form.customerPhone,
                            onValueChange = vm::setCustomerPhone,
                            label         = "Phone (WhatsApp)",
                            modifier      = Modifier.weight(1f),
                            keyboardType  = KeyboardType.Phone,
                            leadingIcon   = Icons.Outlined.Phone
                        )
                        PhoenixField(
                            value         = form.customerGstin,
                            onValueChange = vm::setCustomerGstin,
                            label         = "GSTIN",
                            modifier      = Modifier.weight(1f),
                            capitalization = KeyboardCapitalization.Characters
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    PhoenixField(
                        value          = form.customerAddress,
                        onValueChange  = vm::setCustomerAddress,
                        label          = "Address",
                        singleLine     = false,
                        maxLines       = 2,
                        leadingIcon    = Icons.Outlined.LocationOn
                    )
                }
            }

            // ── Invoice Meta Card ─────────────────────────────────────
            item {
                SectionCard(title = "Invoice Details", icon = Icons.Outlined.Receipt) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PhoenixField(
                            value         = form.invoiceNumber,
                            onValueChange = vm::setInvoiceNumber,
                            label         = "Invoice No.",
                            modifier      = Modifier.weight(1f)
                        )
                        DateField(
                            value         = form.invoiceDate,
                            label         = "Date *",
                            onPick        = vm::setInvoiceDate,
                            modifier      = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DateField(
                            value         = form.dueDate,
                            label         = "Due Date",
                            onPick        = vm::setDueDate,
                            modifier      = Modifier.weight(1f)
                        )
                        PhoenixField(
                            value         = form.amountPaid,
                            onValueChange = vm::setAmountPaid,
                            label         = "Paid (₹)",
                            modifier      = Modifier.weight(1f),
                            keyboardType  = KeyboardType.Decimal,
                            leadingIcon   = Icons.Outlined.CurrencyRupee
                        )
                    }
                }
            }

            // ── Items ─────────────────────────────────────────────────
            item {
                Card(
                    shape     = RoundedCornerShape(16.dp),
                    colors    = CardDefaults.cardColors(containerColor = Color.White),
                    border    = BorderStroke(1.dp, CardBorder),
                    elevation = CardDefaults.cardElevation(1.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier             = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment    = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Inventory, null,
                                    tint = PhoenixRed, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Items", style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold, color = PhoenixNavy)
                            }
                            FilledTonalButton(
                                onClick = { vm.addItem() },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add", fontSize = 13.sp)
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        // Column headers
                        Row(
                            modifier    = Modifier
                                .fillMaxWidth()
                                .background(PhoenixNavy.copy(alpha = 0.08f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text("Item", modifier = Modifier.weight(2.2f), fontSize = 9.sp,
                                fontWeight = FontWeight.Bold, color = OnSurfaceVar)
                            Text("Qty", modifier = Modifier.weight(0.7f), fontSize = 9.sp,
                                fontWeight = FontWeight.Bold, color = OnSurfaceVar, textAlign = TextAlign.Center)
                            Text("Rate", modifier = Modifier.weight(1.1f), fontSize = 9.sp,
                                fontWeight = FontWeight.Bold, color = OnSurfaceVar, textAlign = TextAlign.End)
                            Text("Tax%", modifier = Modifier.weight(0.7f), fontSize = 9.sp,
                                fontWeight = FontWeight.Bold, color = OnSurfaceVar, textAlign = TextAlign.Center)
                            Text("Total", modifier = Modifier.weight(1.0f), fontSize = 9.sp,
                                fontWeight = FontWeight.Bold, color = OnSurfaceVar, textAlign = TextAlign.End)
                            Spacer(modifier = Modifier.width(28.dp))
                        }

                        Spacer(Modifier.height(4.dp))

                        form.items.forEachIndexed { idx, item ->
                            ItemRow(
                                item       = item,
                                index      = idx,
                                onUpdate   = { block -> vm.updateItem(item.id, block) },
                                onRemove   = { vm.removeItem(item.id) },
                                onSuggest  = { q ->
                                    scope.launch { vm.suggestItems(q) }
                                    emptyList()
                                }
                            )
                            if (idx < form.items.lastIndex)
                                Divider(color = Divider, modifier = Modifier.padding(vertical = 4.dp))
                        }
                    }
                }
            }

            // ── Template Selector ─────────────────────────────────────
            item {
                SectionCard(title = "Invoice Template", icon = Icons.Outlined.Palette) {
                    val templates = listOf(
                        "Minimal Modern", "GST Professional",
                        "Elegant Corporate", "Compact Retail", "Creative Bold"
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        templates.chunked(2).forEachIndexed { rowIdx, row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEachIndexed { colIdx, name ->
                                    val idx = rowIdx * 2 + colIdx
                                    val sel = form.template == idx
                                    Surface(
                                        modifier    = Modifier
                                            .weight(1f)
                                            .clickable { vm.setTemplate(idx) },
                                        shape       = RoundedCornerShape(10.dp),
                                        color       = if (sel) PhoenixRed else SurfaceVariant,
                                        border      = if (sel) BorderStroke(0.dp, Color.Transparent)
                                                      else BorderStroke(1.dp, Divider)
                                    ) {
                                        Row(
                                            modifier          = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (sel) Icon(Icons.Default.Check, null,
                                                tint = Color.White, modifier = Modifier.size(14.dp))
                                            else Spacer(Modifier.size(14.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(name,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = if (sel) Color.White else OnSurface)
                                        }
                                    }
                                }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // ── Notes ─────────────────────────────────────────────────
            item {
                SectionCard(title = "Notes / Terms", icon = Icons.Outlined.Notes) {
                    PhoenixField(
                        value          = form.notes,
                        onValueChange  = vm::setNotes,
                        label          = "Payment terms, bank details…",
                        singleLine     = false,
                        maxLines       = 4,
                        capitalization = KeyboardCapitalization.Sentences
                    )
                }
            }
        }
    }

    // Customer search sheet
    if (showCustomerSearch) {
        CustomerSearchSheet(
            repo     = repo,
            onSelect = { c -> vm.applyCustomer(c); showCustomerSearch = false },
            onDismiss = { showCustomerSearch = false }
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// ITEM ROW
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun ItemRow(
    item: com.phoenix.invoice.ui.viewmodel.DraftItem,
    index: Int,
    onUpdate: (com.phoenix.invoice.ui.viewmodel.DraftItem.() -> com.phoenix.invoice.ui.viewmodel.DraftItem) -> Unit,
    onRemove: () -> Unit,
    onSuggest: (String) -> List<String>
) {
    fun numField(
        value: Double, zero: Double = 0.0,
        onChg: (Double) -> Unit,
        label: String,
        modifier: Modifier = Modifier
    ) {
        val txt = remember(value) {
            if (value == zero) "" else
                if (value == value.toLong().toDouble()) value.toLong().toString()
                else "%.2f".format(value)
        }
        var local by remember(value) { mutableStateOf(txt) }
        BasicNumberField(
            value         = local,
            onValueChange = { s ->
                local = s
                onChg(s.toDoubleOrNull() ?: zero)
            },
            label    = label,
            modifier = modifier
        )
    }

    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        // Row 1: Name + Delete
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier         = Modifier
                    .size(22.dp)
                    .background(PhoenixRed, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text("${index + 1}", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(6.dp))
            var nameLocal by remember(item.name) { mutableStateOf(item.name) }
            OutlinedTextField(
                value         = nameLocal,
                onValueChange = { v -> nameLocal = v; onUpdate { copy(name = v) } },
                modifier      = Modifier.weight(1f).height(46.dp),
                placeholder   = { Text("Item / service name", fontSize = 12.sp, color = OnSurfaceVar) },
                singleLine    = true,
                textStyle     = TextStyle(fontSize = 13.sp),
                colors        = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor   = PhoenixRed,
                    unfocusedBorderColor = Divider
                ),
                shape = RoundedCornerShape(8.dp)
            )
            Spacer(Modifier.width(4.dp))
            IconButton(onClick = onRemove, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.Close, null, tint = ErrorRed, modifier = Modifier.size(16.dp))
            }
        }

        Spacer(Modifier.height(4.dp))

        // Row 2: Qty | Rate | Tax% | Total
        Row(
            modifier            = Modifier.fillMaxWidth().padding(start = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment   = Alignment.CenterVertically
        ) {
            var qtyLocal by remember(item.quantity) { mutableStateOf(if (item.quantity == 1.0) "1" else item.quantity.toString()) }
            BasicNumberField(qtyLocal, { v -> qtyLocal = v; onUpdate { copy(quantity = v.toDoubleOrNull() ?: 1.0) } },
                "Qty", Modifier.weight(0.7f))

            var priceLocal by remember(item.unitPrice) { mutableStateOf(if (item.unitPrice == 0.0) "" else item.unitPrice.toString()) }
            BasicNumberField(priceLocal, { v -> priceLocal = v; onUpdate { copy(unitPrice = v.toDoubleOrNull() ?: 0.0) } },
                "₹ Rate", Modifier.weight(1.1f))

            var taxLocal by remember(item.taxPct) { mutableStateOf(if (item.taxPct == 0.0) "" else item.taxPct.toString()) }
            BasicNumberField(taxLocal, { v -> taxLocal = v; onUpdate { copy(taxPct = v.toDoubleOrNull() ?: 0.0) } },
                "Tax%", Modifier.weight(0.7f))

            // Line total display
            Box(
                modifier         = Modifier
                    .weight(1.0f)
                    .height(40.dp)
                    .background(SurfaceVariant, RoundedCornerShape(8.dp))
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Text(item.lineTotal.toRupee(), fontSize = 11.sp, fontWeight = FontWeight.Bold,
                    color = PhoenixNavy, maxLines = 1)
            }
            Spacer(Modifier.width(28.dp)) // align with delete button above
        }
    }
}

@Composable
fun BasicNumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value         = value,
        onValueChange = onValueChange,
        modifier      = modifier.height(40.dp),
        placeholder   = { Text(label, fontSize = 9.sp, color = OnSurfaceVar.copy(0.6f)) },
        singleLine    = true,
        textStyle     = TextStyle(fontSize = 11.sp, textAlign = TextAlign.Center),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        colors        = OutlinedTextFieldDefaults.colors(
            focusedBorderColor   = PhoenixRed,
            unfocusedBorderColor = Divider
        ),
        shape         = RoundedCornerShape(8.dp),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
    )
}

// Date picker wrapper
@Composable
fun DateField(value: String, label: String, onPick: (String) -> Unit, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    OutlinedTextField(
        value         = value,
        onValueChange = {},
        label         = { Text(label, fontSize = 12.sp) },
        modifier      = modifier.fillMaxWidth(),
        readOnly      = true,
        singleLine    = true,
        trailingIcon  = { Icon(Icons.Outlined.CalendarToday, null, modifier = Modifier.size(18.dp)) },
        colors        = OutlinedTextFieldDefaults.colors(
            focusedBorderColor   = PhoenixRed,
            unfocusedBorderColor = Divider,
            focusedLabelColor    = PhoenixRed
        ),
        shape = RoundedCornerShape(10.dp)
    )
    DisposableEffect(Unit) {
        onDispose { }
    }
    Box(modifier = modifier.matchParentSize().clickable {
        showDatePicker(ctx, value.ifEmpty { "" }, onPick)
    })
}

// Customer search bottom sheet
@Composable
fun CustomerSearchSheet(
    repo: com.phoenix.invoice.data.repository.InvoiceRepository,
    onSelect: (Customer) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Customer>>(emptyList()) }

    LaunchedEffect(query) {
        results = if (query.length >= 1) repo.searchCustomers(query) else repo.recentCustomers()
    }
    LaunchedEffect(Unit) { results = repo.recentCustomers() }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Select Customer", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value         = query,
                onValueChange = { query = it },
                label         = { Text("Search by name or phone") },
                modifier      = Modifier.fillMaxWidth(),
                leadingIcon   = { Icon(Icons.Default.Search, null) },
                singleLine    = true,
                colors        = OutlinedTextFieldDefaults.colors(focusedBorderColor = PhoenixRed),
                shape         = RoundedCornerShape(10.dp)
            )
            Spacer(Modifier.height(8.dp))
            if (results.isEmpty()) {
                Text("No customers found. Start typing a new name above.",
                    color = OnSurfaceVar, fontSize = 13.sp, modifier = Modifier.padding(8.dp))
            } else {
                results.forEach { c ->
                    ListItem(
                        headlineContent   = { Text(c.name, fontWeight = FontWeight.Medium) },
                        supportingContent = { Text(c.phone, color = OnSurfaceVar, fontSize = 12.sp) },
                        leadingContent    = {
                            Box(
                                modifier         = Modifier
                                    .size(38.dp)
                                    .background(PhoenixRed.copy(0.1f), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(c.name.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                                    fontWeight = FontWeight.Bold, color = PhoenixRed)
                            }
                        },
                        modifier = Modifier.clickable { onSelect(c) }
                    )
                    Divider(color = Divider)
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}
