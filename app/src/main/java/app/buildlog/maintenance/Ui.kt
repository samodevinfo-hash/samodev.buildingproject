package app.buildlog.maintenance

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import com.unity3d.mediation.LevelPlayAdSize
import com.unity3d.mediation.banner.LevelPlayBannerAdView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val CATEGORIES = listOf("HVAC", "Plumbing", "Electrical", "Fire safety", "Elevator", "Roof & exterior", "Cleaning", "General")
private val DUE_OPTIONS = listOf("Today" to 0, "1 week" to 7, "1 month" to 30, "3 months" to 90, "6 months" to 180, "1 year" to 365)
private val REPEAT_OPTIONS = listOf("Never" to 0, "Monthly" to 30, "Quarterly" to 90, "6 months" to 180, "Yearly" to 365)

private fun fmt(ms: Long): String = SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(ms))

@Composable
fun BuildLogApp(store: Store, billing: BillingManager, adsReady: Boolean, activity: Activity, startScreen: String? = null) {
    var openProperty by remember {
        mutableStateOf(if (startScreen in listOf("property", "addTask", "pdfGate")) store.properties.firstOrNull()?.id else null)
    }
    var showPaywall by remember { mutableStateOf(startScreen == "paywall") }
    val pro = billing.isPro

    BackHandler(enabled = openProperty != null) { openProperty = null }

    Scaffold(bottomBar = { if (!pro && adsReady) BannerAd() }) { pad ->
        Box(Modifier.padding(pad)) {
            val id = openProperty
            if (id == null) {
                HomeScreen(store, pro, onOpen = { openProperty = it }, onPaywall = { showPaywall = true })
            } else {
                PropertyScreen(store, id, pro, activity, startScreen, onBack = { openProperty = null }, onPaywall = { showPaywall = true })
            }
        }
    }
    if (showPaywall) PaywallDialog(billing, activity) { showPaywall = false }
}

@Composable
fun BannerAd() {
    if (BuildConfig.AD_BANNER.isBlank()) return
    AndroidView(
        modifier = Modifier.fillMaxWidth(),
        factory = { ctx ->
            val config = LevelPlayBannerAdView.Config.Builder().setAdSize(LevelPlayAdSize.BANNER).build()
            LevelPlayBannerAdView(ctx, BuildConfig.AD_BANNER, config).apply { loadAd() }
        },
        onRelease = { it.destroy() }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(store: Store, pro: Boolean, onOpen: (String) -> Unit, onPaywall: () -> Unit) {
    var adding by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("BuildLog") },
                actions = { TextButton(onClick = onPaywall) { Text(if (pro) "PRO ✓" else "Go Pro") } }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = {
                if (!pro && store.properties.size >= FREE_PROPERTIES) onPaywall() else adding = true
            }) { Text("+ Property") }
        }
    ) { pad ->
        if (store.properties.isEmpty()) {
            Column(Modifier.padding(pad).padding(24.dp)) {
                Text("No properties yet", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text("Add a building, then add recurring checks (fire alarm test, boiler service, roof inspection...). BuildLog reminds you and builds the report.")
            }
        } else {
            LazyColumn(Modifier.padding(pad), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(store.properties, key = { it.id }) { p ->
                    val open = store.tasks.count { it.propertyId == p.id }
                    val overdue = store.overdueCount(p.id)
                    Card(Modifier.fillMaxWidth().clickable { onOpen(p.id) }, colors = CardDefaults.cardColors()) {
                        Column(Modifier.padding(16.dp)) {
                            Text(p.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            if (p.address.isNotBlank()) Text(p.address, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "$open open" + if (overdue > 0) "  •  $overdue overdue" else "",
                                color = if (overdue > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (!pro) item {
                    Text("Free plan: up to $FREE_PROPERTIES properties.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
    if (adding) AddPropertyDialog(onDismiss = { adding = false }) { n, a -> store.addProperty(n, a); adding = false }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PropertyScreen(
    store: Store, propertyId: String, pro: Boolean, activity: Activity, startScreen: String?,
    onBack: () -> Unit, onPaywall: () -> Unit,
) {
    val ctx = LocalContext.current
    val property = store.properties.firstOrNull { it.id == propertyId }
    if (property == null) return // deleted; the caller has already navigated back

    val tasks = store.tasks.filter { it.propertyId == propertyId }.sortedBy { it.dueMillis }
    val history = store.history.filter { it.propertyId == propertyId }
    var addingTask by remember { mutableStateOf(startScreen == "addTask") }
    var exportGate by remember { mutableStateOf(startScreen == "pdfGate") }
    var confirmDelete by remember { mutableStateOf(false) }
    val now = System.currentTimeMillis()

    fun doExport() {
        val intent = PdfReport.build(ctx, property, tasks, history)
        ctx.startActivity(android.content.Intent.createChooser(intent, "Share report"))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(property.name) },
                navigationIcon = { TextButton(onClick = onBack) { Text("‹ Back") } },
                actions = {
                    TextButton(onClick = { if (pro) doExport() else exportGate = true }) { Text("PDF") }
                    TextButton(onClick = { confirmDelete = true }) { Text("Delete") }
                }
            )
        },
        floatingActionButton = { ExtendedFloatingActionButton(onClick = { addingTask = true }) { Text("+ Task") } }
    ) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (tasks.isEmpty()) item { Text("No open tasks. Tap + Task to add a check or repair.") }
            items(tasks, key = { it.id }) { t ->
                val overdue = t.dueMillis < now
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text(t.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${t.category}  •  ${if (overdue) "OVERDUE " else "due "}${fmt(t.dueMillis)}" +
                                if (t.repeatDays > 0) "  •  repeats" else "",
                            color = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (t.notes.isNotBlank()) Text(t.notes, style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                store.completeTask(t)
                                AdManager.onTaskCompleted(activity, pro)
                            }) { Text("Done") }
                            TextButton(onClick = { store.deleteTask(t.id) }) { Text("Remove") }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(8.dp)); Text("Completed log", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold) }
            if (history.isEmpty()) item { Text("Nothing completed yet.", style = MaterialTheme.typography.bodySmall) }
            items(history.take(15), key = { it.id }) { h ->
                Text("${fmt(h.doneMillis)}  •  ${h.title} (${h.category})", style = MaterialTheme.typography.bodySmall)
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (addingTask) AddTaskDialog(
        onDismiss = { addingTask = false },
        onSave = { title, cat, dueDays, repeat, notes ->
            store.addTask(propertyId, title, cat, System.currentTimeMillis() + dueDays * DAY_MS, repeat, notes)
            addingTask = false
        }
    )

    if (exportGate) AlertDialog(
        onDismissRequest = { exportGate = false },
        title = { Text("Export PDF report") },
        text = { Text("PDF reports are a Pro feature. You can watch one short ad to export this report once, or go Pro for unlimited exports and no ads.") },
        confirmButton = {
            Button(onClick = { exportGate = false; onPaywall() }) { Text("Go Pro") }
        },
        dismissButton = {
            TextButton(onClick = {
                exportGate = false
                AdManager.showRewarded(
                    activity,
                    onReward = { doExport() },
                    onUnavailable = { Toast.makeText(ctx, "No ad available right now. Try again in a minute.", Toast.LENGTH_SHORT).show() }
                )
            }) { Text("Watch ad") }
        }
    )

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete property?") },
        text = { Text("This removes ${property.name} with all its tasks and history from this device. It cannot be undone.") },
        confirmButton = { Button(onClick = { confirmDelete = false; store.deleteProperty(propertyId); onBack() }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
    )
}

@Composable
private fun AddPropertyDialog(onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    val focus = LocalFocusManager.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New property") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next))
                OutlinedTextField(address, { address = it }, label = { Text("Address (optional)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }))
            }
        },
        confirmButton = { Button(enabled = name.isNotBlank(), onClick = { onSave(name, address) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddTaskDialog(onDismiss: () -> Unit, onSave: (String, String, Int, Int, String) -> Unit) {
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(CATEGORIES.last()) }
    var dueDays by remember { mutableStateOf(7) }
    var repeat by remember { mutableStateOf(0) }
    val focus = LocalFocusManager.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New task") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("What needs doing?") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }))
                Text("Category", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CATEGORIES.forEach { c -> FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) }) }
                }
                Text("Due in", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DUE_OPTIONS.forEach { (l, d) -> FilterChip(selected = dueDays == d, onClick = { dueDays = d }, label = { Text(l) }) }
                }
                Text("Repeat", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    REPEAT_OPTIONS.forEach { (l, d) -> FilterChip(selected = repeat == d, onClick = { repeat = d }, label = { Text(l) }) }
                }
                OutlinedTextField(notes, { notes = it }, label = { Text("Notes (optional)") })
            }
        },
        confirmButton = { Button(enabled = title.isNotBlank(), onClick = { onSave(title, category, dueDays, repeat, notes) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun PaywallDialog(billing: BillingManager, activity: Activity, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose) {
        Surface(shape = RoundedCornerShape(20.dp), tonalElevation = 6.dp) {
            Column(Modifier.padding(20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("BuildLog Pro", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                if (billing.isPro) {
                    Text("You are Pro. Thank you!")
                } else {
                    Text("• Unlimited properties")
                    Text("• Unlimited PDF reports")
                    Text("• No ads")
                    val y = billing.price(BillingManager.PLAN_YEARLY)
                    val m = billing.price(BillingManager.PLAN_MONTHLY)
                    val trial = billing.hasTrial(BillingManager.PLAN_YEARLY)
                    Button(
                        modifier = Modifier.fillMaxWidth(), enabled = y != null,
                        onClick = { billing.launch(activity, BillingManager.PLAN_YEARLY) }
                    ) { Text(if (y == null) "Loading…" else (if (trial) "Try 7 days free, then $y / year" else "$y / year (best value)")) }
                    OutlinedButton(
                        modifier = Modifier.fillMaxWidth(), enabled = m != null,
                        onClick = { billing.launch(activity, BillingManager.PLAN_MONTHLY) }
                    ) { Text(if (m == null) "Loading…" else "$m / month") }
                    Text(
                        "Subscriptions renew automatically until cancelled. Manage or cancel any time in Google Play > Payments & subscriptions.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    TextButton(onClick = { billing.refresh() }) { Text("Restore purchases") }
                }
                TextButton(modifier = Modifier.align(Alignment.End), onClick = onClose) { Text("Close") }
            }
        }
    }
}
