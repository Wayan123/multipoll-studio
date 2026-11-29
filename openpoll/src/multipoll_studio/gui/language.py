"""The UI language is fixed for the session; changing it never interrupts a poll."""
from functools import lru_cache
from PySide6.QtCore import QSettings


@lru_cache(maxsize=1)
def indonesian() -> bool:
    return QSettings("MultiPoll Studio", "MultiPoll Studio").value("language", "en") == "id"


def tr(english: str, indonesia: str) -> str:
    return indonesia if indonesian() else english


_LABELS = {
    "Response ok": "Respons diterima",
    "Timeout Error": "Waktu tunggu habis",
    "CRC Error": "Kesalahan CRC",
    "Response Error": "Kesalahan respons",
    "Write Error": "Kesalahan tulis",
    "Read Error": "Kesalahan baca",
    "No Connection": "Tidak ada koneksi",
    "Data Uninitialized": "Data belum diinisialisasi",
    "Bytes Missing Error": "Byte tidak lengkap",
    "Byte Count Error": "Jumlah byte salah",
    "Transaction ID Error": "ID transaksi salah",
    "Unknown Exception": "Eksepsi tidak dikenal",
    "Illegal Function": "Fungsi tidak valid",
    "Illegal Data Address": "Alamat data tidak valid",
    "Illegal Data Value": "Nilai data tidak valid",
    "Slave Device Failure": "Perangkat gagal",
    "Acknowledge": "Diakui",
    "Slave Device Busy": "Perangkat sibuk",
    "NAK-Negative Acknowledgment": "Pengakuan negatif (NAK)",
    "Memory Parity Error": "Kesalahan paritas memori",
    "Gateway Path Unavailable": "Jalur gateway tidak tersedia",
    "Gateway Target Device Failed to Respond": "Perangkat tujuan gateway tidak merespons",
    "None": "Tidak ada",
    "Even": "Genap",
    "Odd": "Ganjil",
    "Active poll": "Polling aktif",
    "Connection": "Koneksi",
    "Diagnostics": "Diagnostik",
    "Comma": "Koma",
    "No check": "Tanpa pemeriksaan"
}


def label(value: str) -> str:
    return _LABELS.get(value, value) if indonesian() else value
