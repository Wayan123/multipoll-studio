package id.multipoll.field

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val writeFunctions get() = listOf(bilingual("FC05 · Satu coil", "FC05 · Single coil"), bilingual("FC06 · Satu register", "FC06 · Single register"))
private val coilStates get() = listOf(bilingual("0 · Mati", "0 · Off"), bilingual("1 · Aktif", "1 · On"))
private data class WriteOrder(val target: String, val unit: Int, val fc: Int, val address: Int, val value: Int, val timeout: Int) {
    val readFc get() = if (fc == 5) 1 else 3
    val displayValue get() = if (fc == 5) coilStates[value] else value.toString()
}

@Composable
internal fun WriteScreen(session: FieldSession, state: SessionView, initialUnit: String, verify: (ReadSetup) -> Unit) {
    var fc by remember { mutableIntStateOf(5) }
    var unit by remember { mutableStateOf(initialUnit) }
    var address by remember { mutableStateOf("") }
    var rawValue by remember { mutableStateOf("") }
    var timeout by remember { mutableStateOf("1000") }
    var pending by remember(state.unlocked) { mutableStateOf<WriteOrder?>(null) }
    var submitted by remember { mutableStateOf<WriteOrder?>(null) }
    val canEdit = state.idle && state.unlocked

    submitted?.let { last ->
        Surface(color = FieldColors.primaryContainer, contentColor = FieldColors.onPrimaryContainer,
            shape = ControlShape, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(bilingual("Verifikasi titik terakhir", "Verify the last point"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(bilingual("Unit ${last.unit} · FC0${last.readFc} · Alamat ${last.address}\nNilai untuk dibandingkan: ${last.displayValue}", "Unit ${last.unit} · FC0${last.readFc} · Address ${last.address}\nExpected value: ${last.displayValue}"),
                    fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyMedium)
                Text(bilingual("Respons tulis saja belum membuktikan nilai berubah. Baca balik hanya jika titik ini aman dibaca.", "A write response does not prove the value changed. Only read back a point if it is safe to do so."),
                    style = MaterialTheme.typography.bodyMedium)
                SecondaryAction(bilingual("Baca balik dengan FC0${last.readFc}", "Read back with FC0${last.readFc}"), state.idle, {
                    if (session.connected && session.target == last.target && !session.busy && !session.polling) {
                        verify(ReadSetup(unit = last.unit.toString(), fc = last.readFc, address = last.address.toString(),
                            count = "1", timeout = last.timeout.toString()))
                    }
                })
            }
        }
    }
    Section(bilingual("Izin tulis sesi", "Session write permission"))
    Row(Modifier.fillMaxWidth().toggleable(value = state.unlocked, role = Role.Switch, enabled = state.idle,
        onValueChange = session::unlock).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(if (state.unlocked) bilingual("Tulis diizinkan", "Writes enabled") else bilingual("Tulis terkunci", "Writes locked"), fontWeight = FontWeight.Bold)
            Hint(when {
                !state.connected -> bilingual("Hubungkan adaptor di tab Port.", "Connect an adapter on the Port tab.")
                state.polling -> bilingual("Hentikan polling di tab Baca terlebih dahulu.", "Stop polling on the Read tab first.")
                state.unlocked -> bilingual("Matikan izin untuk mengunci kembali.", "Turn permission off to lock writes again.")
                else -> bilingual("Aktifkan hanya untuk titik uji yang diizinkan.", "Enable only for an authorized test point.")
            })
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = state.unlocked, onCheckedChange = null, enabled = state.idle)
    }
    if (!state.unlocked) return
    Section(bilingual("Perintah tulis", "Write command"))
    Choice(bilingual("Fungsi", "Function"), writeFunctions[fc - 5], writeFunctions, canEdit) {
        if (fc != it + 5) { fc = it + 5; address = ""; rawValue = "" }
    }
    PairFields({ NumberInput("Unit (1–247)", unit, canEdit) { unit = it } },
        { NumberInput(bilingual("Alamat (basis 0)", "Address (base 0)"), address, canEdit) { address = it } })
    if (fc == 5) Choice(bilingual("Nilai coil", "Coil value"), rawValue.toIntOrNull()?.let { coilStates.getOrNull(it) } ?: bilingual("Pilih nilai", "Choose a value"),
        coilStates, canEdit) { rawValue = it.toString() }
    else NumberInput(bilingual("Nilai register (0–65535)", "Register value (0–65535)"), rawValue, canEdit) { rawValue = it }
    NumberInput("Timeout (ms)", timeout, canEdit) { timeout = it }
    val u = unit.toIntOrNull() ?: -1
    val a = address.toIntOrNull() ?: -1
    val v = rawValue.toIntOrNull() ?: -1
    val t = timeout.toIntOrNull() ?: -1
    val error = when {
        u !in 1..247 -> bilingual("Unit harus antara 1 dan 247. Broadcast tidak diizinkan.", "Unit must be between 1 and 247. Broadcast is not allowed.")
        a !in 0..65535 -> bilingual("Isi alamat protokol antara 0 dan 65535.", "Enter a protocol address between 0 and 65535.")
        fc == 5 && v !in 0..1 -> bilingual("Pilih nilai coil yang akan ditulis.", "Choose the coil value to write.")
        v !in 0..65535 -> bilingual("Isi nilai register antara 0 dan 65535.", "Enter a register value between 0 and 65535.")
        t !in 100..10000 -> bilingual("Timeout harus antara 100 dan 10000 ms.", "Timeout must be between 100 and 10000 ms.")
        else -> null
    }
    if (error != null) Hint(error)
    Action(bilingual("Tinjau perintah", "Review command"), canEdit && error == null, { pending = WriteOrder(state.target, u, fc, a, v, t) })

    pending?.let { order ->
        AlertDialog(onDismissRequest = { pending = null }, title = { Text(bilingual("Kirim perintah tulis?", "Send this write command?")) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(order.target, fontWeight = FontWeight.Bold)
                    Text(bilingual("Unit: ${order.unit}\nFungsi: ${writeFunctions[order.fc - 5]}\nAlamat (basis 0): ${order.address}\nNilai: ${order.displayValue}", "Unit: ${order.unit}\nFunction: ${writeFunctions[order.fc - 5]}\nAddress (base 0): ${order.address}\nValue: ${order.displayValue}"),
                        fontFamily = FontFamily.Monospace)
                    Text(bilingual("Pastikan ini titik yang diizinkan. Perintah dikirim sekali. Jika respons hilang, hasilnya tidak diketahui.", "Confirm this is an authorized point. The command is sent once. If the response is lost, the outcome is unknown."))
                }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text(bilingual("Batal", "Cancel")) } },
            confirmButton = { Button(enabled = canEdit && order.target == state.target,
                colors = ButtonDefaults.buttonColors(containerColor = FieldColors.error), onClick = {
                    if (pending == order && session.connected && session.unlocked && session.target == order.target &&
                        !session.busy && !session.polling) {
                        pending = null
                        submitted = order
                        session.write(order.unit, order.fc, order.address, order.value, order.timeout)
                        rawValue = ""
                    } else pending = null
                }) { Text(bilingual("Kirim sekali", "Send once")) } })
    }
}
