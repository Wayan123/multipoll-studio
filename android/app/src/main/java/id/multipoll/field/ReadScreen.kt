package id.multipoll.field

import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private val readFunctions get() = listOf("FC01 · Coil", bilingual("FC02 · Input diskret", "FC02 · Discrete input"), "FC03 · Holding register", "FC04 · Input register")

@Composable
internal fun ReadScreen(session: FieldSession, state: SessionView, read: ReadSetup, update: (ReadSetup) -> Unit) {
    SamplePanel(state)
    if (state.polling) Action(bilingual("Hentikan polling", "Stop polling"), true, session::stop)
    Section(bilingual("Permintaan baca", "Read request"))
    val editable = !state.busy && !state.polling
    Choice(bilingual("Fungsi", "Function"), readFunctions[read.fc - 1], readFunctions, editable) { update(read.copy(fc = it + 1)) }
    PairFields({ NumberInput("Unit (1–247)", read.unit, editable) { update(read.copy(unit = it)) } },
        { NumberInput(bilingual("Alamat awal", "Start address"), read.address, editable) { update(read.copy(address = it)) } })
    NumberInput(bilingual("Jumlah ${if (read.fc <= 2) "bit" else "register"}", "Quantity (${if (read.fc <= 2) "bits" else "registers"})"), read.count, editable) { update(read.copy(count = it)) }
    Hint(bilingual("Alamat protokol dimulai dari 0. Gunakan offset dari manual, bukan nomor referensi seperti 40001.", "Protocol addresses start at 0. Use the offset in the manual, not a reference number such as 40001."))
    PairFields({ NumberInput("Timeout (ms)", read.timeout, editable) { update(read.copy(timeout = it)) } },
        { NumberInput("Interval (ms)", read.interval, editable) { update(read.copy(interval = it)) } })
    val unit = read.unit.toIntOrNull() ?: -1
    val address = read.address.toIntOrNull() ?: -1
    val count = read.count.toIntOrNull() ?: -1
    val timeout = read.timeout.toIntOrNull() ?: -1
    val interval = read.interval.toIntOrNull() ?: -1
    val max = if (read.fc <= 2) 2000 else 125
    val error = when {
        unit !in 1..247 -> bilingual("Unit harus antara 1 dan 247.", "Unit must be between 1 and 247.")
        address !in 0..65535 -> bilingual("Alamat awal harus antara 0 dan 65535.", "Start address must be between 0 and 65535.")
        count !in 1..max -> bilingual("Jumlah untuk ${readFunctions[read.fc - 1]} harus antara 1 dan $max.", "Quantity for ${readFunctions[read.fc - 1]} must be between 1 and $max.")
        count > 65536 - address -> bilingual("Alamat akhir melampaui 65535. Kurangi jumlah atau alamat awal.", "End address exceeds 65535. Reduce the quantity or start address.")
        timeout !in 100..10000 -> bilingual("Timeout harus antara 100 dan 10000 ms.", "Timeout must be between 100 and 10000 ms.")
        else -> null
    }
    val validInterval = interval in 100..60000
    if (error != null || !validInterval) Text(error ?: bilingual("Interval polling harus antara 100 dan 60000 ms.", "Polling interval must be between 100 and 60000 ms."),
        color = FieldColors.error, style = MaterialTheme.typography.bodyMedium)
    if (!state.connected) Hint(bilingual("Hubungkan adaptor di tab Port sebelum membaca.", "Connect an adapter on the Port tab before reading."))
    Action(bilingual("Baca sekali", "Read once"), state.idle && error == null, {
        session.read(unit, read.fc, address, count, timeout, if (validInterval) interval else 1000, false)
    })
    if (state.polling) SecondaryAction(bilingual("Hentikan polling", "Stop polling"), true, session::stop)
    else SecondaryAction(bilingual("Mulai polling", "Start polling"), state.idle && error == null && validInterval, {
        session.read(unit, read.fc, address, count, timeout, interval, true)
    })
}

@Composable
private fun SamplePanel(state: SessionView) {
    var expanded by remember { mutableStateOf(false) }
    Surface(modifier = Modifier.fillMaxWidth(), color = FieldColors.surfaceVariant, shape = RoundedCornerShape(8.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(bilingual("Sampel terakhir", "Last sample"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (state.sample.isBlank() || state.sampleTimeMs == 0L) {
                Hint(when {
                    !state.connected -> bilingual("Belum ada sampel. Buka port, lalu pilih Baca sekali.", "No samples yet. Open a port, then select Read once.")
                    state.busy || state.polling -> bilingual("Menunggu hasil pembacaan pertama.", "Waiting for the first read.")
                    else -> bilingual("Belum ada sampel. Pilih fungsi dan alamat, lalu baca sekali.", "No samples yet. Choose a function and address, then read once.")
                })
            } else {
                SelectionContainer {
                    Text(state.sample, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyLarge,
                        maxLines = if (expanded) Int.MAX_VALUE else 4, overflow = TextOverflow.Ellipsis)
                }
                if (state.sample.length > 48 || state.sample.count { it == '\n' } >= 3) {
                    TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) bilingual("Ringkas", "Show less") else bilingual("Lihat semua nilai", "Show all values")) }
                }
                SampleAge(state.sampleTimeMs)
            }
        }
    }
}

@Composable
private fun SampleAge(receivedAt: Long) {
    val seconds by produceState(0L, receivedAt) {
        while (true) {
            value = ((SystemClock.elapsedRealtime() - receivedAt) / 1000).coerceAtLeast(0)
            delay(1000)
        }
    }
    Hint(if (seconds < 60) bilingual("Diterima $seconds detik lalu", "Received $seconds s ago") else bilingual("Diterima ${seconds / 60} menit lalu", "Received ${seconds / 60} min ago"))
}
