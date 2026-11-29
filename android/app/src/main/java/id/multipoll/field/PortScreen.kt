package id.multipoll.field

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val baudRates = listOf(1200, 2400, 4800, 9600, 19200, 38400, 57600, 115200)
private val baudLabels = baudRates.map(Int::toString)
private val parities get() = listOf(bilingual("Tanpa (N)", "None (N)"), bilingual("Ganjil (O)", "Odd (O)"), bilingual("Genap (E)", "Even (E)"))
private val stopBits = listOf("1", "2")

@Composable
internal fun PortScreen(session: FieldSession, state: SessionView, port: PortSetup,
                        setPort: (PortSetup) -> Unit, onRead: () -> Unit) {
    val canEdit = !state.connected && !state.busy
    val selected = port.name?.takeIf { it in state.devices }
    if (state.connected) {
        Section(bilingual("Parameter port", "Port settings"))
        Text("${port.baud} baud  ·  8${"NOE"[port.parity]}${port.stop}",
            fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.titleMedium)
        Hint(bilingual("Membuka port tidak mengirim perintah Modbus. Pilih Baca untuk meminta data dari perangkat.", "Opening a port does not send a Modbus command. Select Read to request device data."))
        Action(bilingual("Buka pembacaan", "Open Read"), true, onRead)
        SecondaryAction(bilingual("Putuskan sambungan", "Disconnect"), true, session::disconnect)
        return
    }
    Section(bilingual("Adaptor dan port", "Adapter and port"))
    if (state.devices.isEmpty()) {
        Surface(color = FieldColors.surfaceVariant, shape = RoundedCornerShape(8.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(bilingual("HP  ›  OTG  ›  USB–RS485", "Phone  ›  OTG  ›  USB–RS485"), fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Hint(bilingual("Pasang dongle melalui adaptor OTG data. Nyalakan perangkat Modbus dengan catu dayanya sendiri, lalu periksa USB lagi.", "Connect the dongle through a data-capable OTG adapter. Power the Modbus device separately, then check USB again."))
            }
        }
    } else Choice(bilingual("Port USB", "USB port"), selected ?: bilingual("Pilih adaptor dan port", "Choose an adapter and port"), state.devices, canEdit) {
        setPort(port.copy(name = state.devices[it]))
    }
    SecondaryAction(bilingual("Periksa USB lagi", "Check USB again"), canEdit, session::refresh)
    Section(bilingual("Parameter serial", "Serial settings"))
    Choice(bilingual("Laju baud", "Baud rate"), port.baud.toString(), baudLabels, canEdit) {
        setPort(port.copy(baud = baudRates[it]))
    }
    PairFields({ Choice(bilingual("Paritas", "Parity"), parities[port.parity], parities, canEdit) {
        setPort(port.copy(parity = it))
    } }, { Choice(bilingual("Bit stop", "Stop bits"), port.stop.toString(), stopBits, canEdit) {
        setPort(port.copy(stop = it + 1))
    } })
    Hint(bilingual("8 bit data. Gunakan baud, paritas dan bit stop dari manual sensor, inverter atau perangkat RTU. Hanya satu master per bus.", "8 data bits. Match the baud rate, parity and stop bits to the device manual. Use only one master per bus."))
    Action(bilingual("Hubungkan port", "Connect port"), canEdit && selected != null, {
        val index = session.devices.indexOf(selected)
        if (index >= 0) session.connect(index, port.baud, port.parity, port.stop)
    })
}
